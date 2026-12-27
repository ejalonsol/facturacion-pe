package pe.facturacion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import pe.facturacion.ventas.dominio.EnviadorCorreo;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ventas contra el MySQL local (facturacion_test, se recrea al arrancar): emisión con salida de stock en la
 * misma transacción, correlativo sin repetir con emisiones a la vez, reglas de cliente y de detracción,
 * notas de crédito con y sin devolución, nota de débito, anulación, PDF, correo después del commit
 * (también cuando falla), cotización facturada, permisos y aislamiento entre empresas.
 * El reloj está fijo en el 15/12/2026 porque la fecha de emisión tiene un plazo.
 * Ejecutar con: mvn test -Dexcluded.groups=none
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class VentasIntegrationTest {

    static final String HOY = "2026-12-15";

    /** Correo de pruebas: guarda lo enviado o falla a pedido. */
    static class CorreoFalso implements EnviadorCorreo {
        volatile boolean fallar;
        final List<Correo> enviados = new CopyOnWriteArrayList<>();

        @Override public boolean configurado() { return true; }

        @Override
        public void enviar(Correo c) {
            if (fallar) throw new IllegalStateException("SMTP caído");
            enviados.add(c);
        }
    }

    @TestConfiguration
    static class Configuracion {
        @Bean
        FlywayMigrationStrategy limpiarYMigrar() {
            return (Flyway f) -> {
                f.clean();
                f.migrate();
            };
        }

        @Bean
        @Primary
        Clock relojFijo() {
            return Clock.fixed(Instant.parse(HOY + "T15:00:00Z"), ZoneId.of("America/Lima"));
        }

        @Bean
        @Primary
        CorreoFalso correoFalso() {
            return new CorreoFalso();
        }
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CorreoFalso correo;

    private String token;
    private long a;
    private long pri;

    @Test
    void ventasNotasYCorreo() throws Exception {
        token = body(login("super@test.pe", "Prueba12345")).get("accessToken").asText();
        a = crearEmpresa("20131312955", "Andina SAC");
        long b = crearEmpresa("20100070970", "Bodega Sur SAC");
        for (String s : List.of("01:F001", "03:B001", "07:FC01", "08:FD01")) {
            enviar(post("/api/series"), "{\"tipoComprobante\":\"%s\",\"serie\":\"%s\",\"ultimoCorrelativo\":0}"
                    .formatted(s.substring(0, 2), s.substring(3))).andExpect(status().isCreated());
        }
        pri = id(enviar(post("/api/almacenes"), "{\"codigo\":\"PRI\",\"nombre\":\"Principal\"}"));
        long proveedor = id(enviar(post("/api/proveedores"),
                "{\"tipoDocumento\":\"6\",\"numeroDocumento\":\"20100070970\",\"nombre\":\"Distribuidora SAC\"}"));
        long empresaCliente = id(enviar(post("/api/clientes"),
                "{\"tipoDocumento\":\"6\",\"numeroDocumento\":\"20100070970\",\"nombre\":\"Cliente SAC\",\"email\":\"cliente@test.pe\"}"));
        long persona = id(enviar(post("/api/clientes"),
                "{\"tipoDocumento\":\"1\",\"numeroDocumento\":\"45678912\",\"nombre\":\"Rosa Quispe\"}"));
        long gaseosa = id(enviar(post("/api/productos"),
                "{\"codigo\":\"GAS-500\",\"descripcion\":\"Gaseosa 500 ml\",\"unidad\":\"NIU\",\"afectacion\":\"10\",\"controlaStock\":true}"));
        long asesoria = id(enviar(post("/api/productos"),
                "{\"codigo\":\"ASESORIA\",\"descripcion\":\"Asesoría contable\",\"unidad\":\"ZZ\",\"afectacion\":\"10\",\"detraccion\":\"022\"}"));
        long nuevo = id(enviar(post("/api/productos"),
                "{\"codigo\":\"NUEVO\",\"descripcion\":\"Sin compras\",\"unidad\":\"NIU\",\"afectacion\":\"10\",\"controlaStock\":true}"));
        enviar(post("/api/compras"), """
                {"proveedorId":%d,"tipoComprobante":"01","serie":"F010","numero":1,"fechaEmision":"2026-12-10","almacenId":%d,
                 "lineas":[{"productoId":%d,"cantidad":10,"precioUnitario":5.90},{"productoId":%d,"cantidad":1,"precioUnitario":1000}]}"""
                .formatted(proveedor, pri, gaseosa, asesoria)).andExpect(status().isCreated());

        JsonNode p = leer("/api/ventas/parametros");
        assertThat(p.get("series")).hasSize(4);
        assertThat(p.get("cuentaDetracciones").asBoolean()).isFalse();

        // --- Factura: precio del producto (8,26 con IGV); 2 × 7,0000000000 = 14,00 + IGV 2,52 = 16,52; sale del stock
        JsonNode f1 = body(venta("01", "F001", empresaCliente, "", linea(gaseosa, 2)).andExpect(status().isCreated()));
        assertThat(f1.get("referencia").asText()).isEqualTo("F001-00000001");
        assertThat(dec(f1.at("/lineas/0"), "valorUnitario")).isEqualByComparingTo("7");
        assertThat(dec(f1.at("/totales"), "opGravadas")).isEqualByComparingTo("14.00");
        assertThat(dec(f1.at("/totales"), "igv")).isEqualByComparingTo("2.52");
        assertThat(dec(f1.at("/totales"), "total")).isEqualByComparingTo("16.52");
        assertThat(stock(gaseosa)).isEqualByComparingTo("8");
        JsonNode k = leer("/api/inventario/kardex?productoId=%d&almacenId=%d&desde=2026-12-01&hasta=2026-12-31".formatted(gaseosa, pri));
        assertThat(k.at("/filas/1/referencia").asText()).isEqualTo("01 F001-00000001");
        assertThat(dec(k.at("/filas/1/salida"), "costoUnitario")).as("el costo de compra con IGV").isEqualByComparingTo("5.90");

        // --- Reglas de cliente y de producto
        venta("01", "F001", persona, "", linea(gaseosa, 1)).andExpect(status().isBadRequest());
        JsonNode b1 = body(venta("03", "B001", null, "", linea(gaseosa, 1)).andExpect(status().isCreated()));
        assertThat(b1.at("/cliente/nombre").asText()).isEqualTo("CLIENTES VARIOS");
        venta("03", "B001", null, "", linea(asesoria, 1)).andExpect(status().isBadRequest()); // S/ 1400 sin documento
        venta("03", "B001", persona, "", linea(nuevo, 1)).andExpect(status().isBadRequest()); // sin precio
        venta("01", "F001", empresaCliente, "\"fechaEmision\":\"2026-12-11\",", linea(gaseosa, 1)).andExpect(status().isBadRequest());

        // --- Sin stock no se emite y el número no se gasta
        venta("01", "F001", empresaCliente, "", linea(gaseosa, 100)).andExpect(status().isBadRequest());
        assertThat(stock(gaseosa)).isEqualByComparingTo("7");

        // --- Dos emisiones a la vez: números distintos y consecutivos
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        Callable<Integer> emitir = () -> body(venta("01", "F001", empresaCliente, "", linea(gaseosa, 1))
                .andExpect(status().isCreated())).get("numero").asInt();
        List<Future<Integer>> numeros = hilos.invokeAll(List.of(emitir, emitir));
        hilos.shutdown();
        Set<Integer> asignados = numeros.stream().map(f -> {
            try { return f.get(); } catch (Exception e) { throw new IllegalStateException(e); }
        }).collect(Collectors.toSet());
        assertThat(asignados).containsExactlyInAnyOrder(2, 3);
        assertThat(stock(gaseosa)).isEqualByComparingTo("5");

        // --- Detracción (022, 12 %): exige la cuenta; neto = 1400 − 168; al crédito, las cuotas suman el neto
        String credito = "\"formaPago\":\"CREDITO\",\"cuotas\":[{\"monto\":616,\"fechaVencimiento\":\"2027-01-15\"},"
                + "{\"monto\":616,\"fechaVencimiento\":\"2027-02-15\"}],";
        venta("01", "F001", empresaCliente, credito, linea(asesoria, 1)).andExpect(status().isBadRequest());
        JsonNode emp = leer("/api/empresas/" + a);
        enviar(put("/api/empresas/" + a), """
                {"ruc":"20131312955","razonSocial":"Andina SAC","cuentaDetracciones":"00-123-456789","version":%d}"""
                .formatted(emp.get("version").asLong())).andExpect(status().isOk());
        venta("01", "F001", empresaCliente, credito.replace("616", "700"), linea(asesoria, 1)).andExpect(status().isBadRequest());
        JsonNode f4 = body(venta("01", "F001", empresaCliente, credito, linea(asesoria, 1)).andExpect(status().isCreated()));
        assertThat(f4.get("numero").asInt()).isEqualTo(4);
        assertThat(dec(f4.at("/detraccion"), "monto")).isEqualByComparingTo("168");
        assertThat(dec(f4, "montoNeto")).isEqualByComparingTo("1232");
        assertThat(f4.get("cuotas")).hasSize(2);

        // --- Nota de crédito por devolución: reingresa al costo de la salida y no pasa de lo vendido
        long idF1 = f1.get("id").asLong();
        JsonNode nc1 = body(nota(idF1, "07", "FC01", "07", "Devuelve una unidad",
                "{\"lineaOrigen\":1,\"cantidad\":1}").andExpect(status().isCreated()));
        assertThat(dec(nc1.at("/totales"), "total")).isEqualByComparingTo("8.26");
        assertThat(nc1.at("/documentoModificado/referencia").asText()).isEqualTo("F001-00000001");
        assertThat(stock(gaseosa)).isEqualByComparingTo("6");
        assertThat(dec(leer("/api/ventas/comprobantes/" + idF1 + "/disponible").at("/lineas/0"), "porDevolver")).isEqualByComparingTo("1");
        nota(idF1, "07", "FC01", "07", "Otra vez", "{\"lineaOrigen\":1,\"cantidad\":2}").andExpect(status().isBadRequest());
        nota(idF1, "07", "FC01", "01", "Anular todo").andExpect(status().isBadRequest()); // ya hay una nota
        nota(idF1, "07", "BC01", "07", "Serie de boleta", "{\"lineaOrigen\":1,\"cantidad\":1}").andExpect(status().isBadRequest());

        // --- Nota de crédito por descuento: no mueve stock ni pasa del saldo
        nota(idF1, "07", "FC01", "04", "Descuento", "{\"descripcion\":\"Descuento\",\"afectacion\":\"10\",\"cantidad\":1,\"precioUnitario\":100}")
                .andExpect(status().isBadRequest());
        JsonNode nc2 = body(nota(idF1, "07", "FC01", "04", "Descuento por pronto pago",
                "{\"descripcion\":\"Descuento por pronto pago\",\"afectacion\":\"10\",\"cantidad\":1,\"precioUnitario\":1}")
                .andExpect(status().isCreated()));
        assertThat(nc2.get("numero").asInt()).isEqualTo(2);
        assertThat(stock(gaseosa)).isEqualByComparingTo("6");
        assertThat(leer("/api/ventas/comprobantes/" + idF1).get("notas")).hasSize(2);

        // --- Anulación: no con notas vigentes; anular la devolución retira su entrada
        anular("/api/ventas/comprobantes/" + idF1).andExpect(status().isBadRequest());
        anular("/api/ventas/comprobantes/" + nc1.get("id").asLong()).andExpect(status().isOk());
        assertThat(stock(gaseosa)).isEqualByComparingTo("5");

        // --- Nota de débito por intereses
        JsonNode nd = body(nota(f4.get("id").asLong(), "08", "FD01", "01", "Pago fuera de plazo",
                "{\"descripcion\":\"Intereses por mora\",\"afectacion\":\"10\",\"cantidad\":1,\"precioUnitario\":10}")
                .andExpect(status().isCreated()));
        assertThat(dec(nd.at("/totales"), "total")).isEqualByComparingTo("10");

        // --- PDF
        for (long id : List.of(f4.get("id").asLong(), nc2.get("id").asLong(), nc1.get("id").asLong())) {
            MvcResult pdf = mvc.perform(conEmpresa(get("/api/ventas/comprobantes/" + id + "/pdf"), a))
                    .andExpect(status().isOk()).andExpect(header().string("Content-Type", "application/pdf")).andReturn();
            assertThat(new String(pdf.getResponse().getContentAsByteArray(), 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
        }

        // --- Correo después del commit; si falla, la boleta sigue emitida y el envío queda pendiente
        JsonNode b2 = body(venta("03", "B001", persona, "\"enviarA\":\"rosa@test.pe\",", linea(gaseosa, 1)).andExpect(status().isCreated()));
        long idB2 = b2.get("id").asLong();
        JsonNode envio = esperarEnvio(idB2, 1);
        assertThat(envio.get("estado").asText()).isEqualTo("ENVIADO");
        assertThat(correo.enviados).hasSize(1);
        assertThat(correo.enviados.get(0).para()).isEqualTo("rosa@test.pe");
        assertThat(new String(correo.enviados.get(0).adjunto(), 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
        correo.fallar = true;
        enviar(post("/api/ventas/comprobantes/" + idB2 + "/envios"), "{\"destinatario\":\"rosa@test.pe\"}")
                .andExpect(status().isAccepted());
        JsonNode fallido = esperarEnvio(idB2, 2);
        assertThat(fallido.get("estado").asText()).isEqualTo("PENDIENTE");
        assertThat(fallido.get("ultimoError").asText()).contains("SMTP caído");
        assertThat(leer("/api/ventas/comprobantes/" + idB2).get("estado").asText()).isEqualTo("EMITIDO");
        correo.fallar = false;

        // --- Cotización: se factura una sola vez
        JsonNode cot = body(enviar(post("/api/ventas/cotizaciones"),
                "{\"clienteId\":%d,\"lineas\":[%s]}".formatted(empresaCliente, linea(gaseosa, 1))).andExpect(status().isCreated()));
        assertThat(cot.get("estado").asText()).isEqualTo("VIGENTE");
        assertThat(cot.get("validaHasta").asText()).isEqualTo("2026-12-30");
        String conCotizacion = "\"cotizacionId\":%d,".formatted(cot.get("id").asLong());
        venta("01", "F001", empresaCliente, conCotizacion, linea(gaseosa, 1)).andExpect(status().isCreated());
        assertThat(leer("/api/ventas/cotizaciones/" + cot.get("id").asLong()).get("estado").asText()).isEqualTo("FACTURADA");
        venta("01", "F001", empresaCliente, conCotizacion, linea(gaseosa, 1)).andExpect(status().isConflict());
        mvc.perform(conEmpresa(get("/api/ventas/cotizaciones/" + cot.get("id").asLong() + "/pdf"), a)).andExpect(status().isOk());

        // --- Aislamiento: otra empresa no ve los comprobantes
        mvc.perform(conEmpresa(get("/api/ventas/comprobantes/" + idF1), b)).andExpect(status().isNotFound());

        // --- Permisos: Ventas emite y ve; no emite notas ni anula
        enviar(post("/api/usuarios"), """
                {"nombre":"Vera Vendedora","email":"vera@test.pe","password":"Inicial123",
                 "accesos":[{"empresaId":%d,"rol":"VENDEDOR"}]}""".formatted(a)).andExpect(status().isCreated());
        token = body(login("vera@test.pe", "Inicial123")).get("accessToken").asText();
        venta("03", "B001", null, "", linea(gaseosa, 1)).andExpect(status().isCreated());
        assertThat(leer("/api/ventas/comprobantes?notas=false").get("totalElements").asInt()).as("F001-1 a 5 y B001-1 a 3").isEqualTo(8);
        nota(idF1, "07", "FC01", "07", "Devolución", "{\"lineaOrigen\":1,\"cantidad\":1}").andExpect(status().isForbidden());
        anular("/api/ventas/comprobantes/" + f4.get("id").asLong()).andExpect(status().isForbidden());

        // --- El superadministrador anula una factura sin notas: su salida vuelve al stock
        token = body(login("super@test.pe", "Prueba12345")).get("accessToken").asText();
        assertThat(stock(gaseosa)).isEqualByComparingTo("2");
        long f3 = leer("/api/ventas/comprobantes?q=F001-3").at("/content/0/id").asLong();
        assertThat(anular("/api/ventas/comprobantes/" + f3).andExpect(status().isOk()).andReturn()).isNotNull();
        assertThat(stock(gaseosa)).isEqualByComparingTo("3");
    }

    private JsonNode esperarEnvio(long comprobante, int cuantos) throws Exception {
        for (int i = 0; i < 100; i++) {
            JsonNode lista = leer("/api/ventas/comprobantes/" + comprobante + "/envios");
            if (lista.size() >= cuantos && lista.get(0).get("intentos").asInt() > 0) return lista.get(0);
            Thread.sleep(100);
        }
        throw new AssertionError("El envío no se intentó");
    }

    private static String linea(long producto, int cantidad) {
        return "{\"productoId\":%d,\"cantidad\":%d}".formatted(producto, cantidad);
    }

    private ResultActions venta(String tipo, String serie, Long cliente, String extra, String... lineas) throws Exception {
        String cuerpo = "{%s\"tipoComprobante\":\"%s\",\"serie\":\"%s\",\"fechaEmision\":\"%s\",\"clienteId\":%s,\"almacenId\":%d,\"lineas\":[%s]}"
                .formatted(extra, tipo, serie, HOY, cliente == null ? "null" : cliente, pri, String.join(",", lineas));
        // Si extra trae su propia fecha, gana la primera aparición: Jackson toma la última, así que se quita la de HOY.
        if (extra.contains("fechaEmision")) cuerpo = cuerpo.replace(",\"fechaEmision\":\"" + HOY + "\"", "");
        return enviar(post("/api/ventas/comprobantes"), cuerpo);
    }

    private ResultActions nota(long comprobante, String tipo, String serie, String motivo, String sustento,
                               String... lineas) throws Exception {
        return enviar(post("/api/ventas/notas"), """
                {"comprobanteId":%d,"tipoComprobante":"%s","serie":"%s","fechaEmision":"%s","motivo":"%s","sustento":"%s","lineas":[%s]}"""
                .formatted(comprobante, tipo, serie, HOY, motivo, sustento, String.join(",", lineas)));
    }

    private ResultActions anular(String ruta) throws Exception {
        long version = leer(ruta).get("version").asLong();
        return enviar(post(ruta + "/anulacion"), "{\"motivo\":\"Emitido por error\",\"version\":%d}".formatted(version));
    }

    private BigDecimal stock(long producto) throws Exception {
        for (JsonNode f : leer("/api/inventario/stock?size=100&almacenId=" + pri).get("content")) {
            if (f.at("/producto/id").asLong() == producto) return dec(f, "cantidad");
        }
        throw new AssertionError("Sin stock del producto " + producto);
    }

    private static BigDecimal dec(JsonNode n, String campo) {
        return n.get(campo).decimalValue();
    }

    private long crearEmpresa(String ruc, String razon) throws Exception {
        return body(mvc.perform(conEmpresa(post("/api/empresas"), null).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ruc\":\"%s\",\"razonSocial\":\"%s\"}".formatted(ruc, razon)))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
    }

    private long id(ResultActions r) throws Exception {
        return body(r.andExpect(status().isCreated()).andReturn()).get("id").asLong();
    }

    private JsonNode leer(String ruta) throws Exception {
        return body(mvc.perform(conEmpresa(get(ruta), a)).andExpect(status().isOk()).andReturn());
    }

    private MockHttpServletRequestBuilder conEmpresa(MockHttpServletRequestBuilder r, Long empresa) {
        r.header("Authorization", "Bearer " + token);
        if (empresa != null) r.header("X-Empresa-Id", empresa);
        return r;
    }

    private ResultActions enviar(MockHttpServletRequestBuilder r, String cuerpo) throws Exception {
        return mvc.perform(conEmpresa(r, a).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private MvcResult login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk()).andReturn();
    }

    private JsonNode body(ResultActions r) throws Exception {
        return body(r.andReturn());
    }

    private JsonNode body(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
