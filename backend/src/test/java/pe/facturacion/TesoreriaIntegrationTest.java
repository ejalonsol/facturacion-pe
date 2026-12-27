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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cobros, pagos e informes contra el MySQL local (facturacion_test, se recrea al arrancar): cuentas por cobrar
 * y por pagar abiertas con cada comprobante, cobros y pagos al contado y parciales, saldo que no se pasa,
 * anulaciones en orden, notas de crédito que abonan, antigüedad de saldos, registros 14.1 y 8.1 (también en
 * Excel), resumen del día y permisos. El reloj está fijo en el 15/12/2026.
 * Ejecutar con: mvn test -Dexcluded.groups=none
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class TesoreriaIntegrationTest {

    static final String HOY = "2026-12-15";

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
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String token;
    private long a;
    private long pri;

    @Test
    void cobrosPagosEInformes() throws Exception {
        token = body(login("super@test.pe", "Prueba12345")).get("accessToken").asText();
        a = crearEmpresa("20131312955", "Andina SAC");
        for (String s : List.of("01:F001", "07:FC01")) {
            enviar(post("/api/series"), "{\"tipoComprobante\":\"%s\",\"serie\":\"%s\",\"ultimoCorrelativo\":0}"
                    .formatted(s.substring(0, 2), s.substring(3))).andExpect(status().isCreated());
        }
        pri = id(enviar(post("/api/almacenes"), "{\"codigo\":\"PRI\",\"nombre\":\"Principal\"}"));
        long proveedor = id(enviar(post("/api/proveedores"),
                "{\"tipoDocumento\":\"6\",\"numeroDocumento\":\"20100070970\",\"nombre\":\"Distribuidora SAC\"}"));
        long cliente = id(enviar(post("/api/clientes"),
                "{\"tipoDocumento\":\"6\",\"numeroDocumento\":\"20100070970\",\"nombre\":\"Cliente SAC\"}"));
        long gaseosa = id(enviar(post("/api/productos"),
                "{\"codigo\":\"GAS-500\",\"descripcion\":\"Gaseosa 500 ml\",\"unidad\":\"NIU\",\"afectacion\":\"10\",\"controlaStock\":true}"));

        // --- Compras: al crédito queda por pagar hasta su vencimiento; al contado pagada, con saldo cero
        String compra = """
                {"proveedorId":%d,"tipoComprobante":"01","serie":"F010","numero":%d,"fechaEmision":"2026-12-10","almacenId":%d,
                 %s"lineas":[{"productoId":%d,"cantidad":10,"precioUnitario":5.90}]}""";
        enviar(post("/api/compras"), compra.formatted(proveedor, 1, pri,
                "\"formaPago\":\"CREDITO\",\"fechaVencimiento\":\"2026-12-10\",", gaseosa)).andExpect(status().isBadRequest());
        JsonNode c1 = body(enviar(post("/api/compras"), compra.formatted(proveedor, 1, pri,
                "\"formaPago\":\"CREDITO\",\"fechaVencimiento\":\"2027-01-09\",", gaseosa)).andExpect(status().isCreated()));
        assertThat(c1.get("formaPago").asText()).isEqualTo("CREDITO");
        assertThat(c1.get("fechaVencimiento").asText()).isEqualTo("2027-01-09");
        enviar(post("/api/compras"), compra.formatted(proveedor, 2, pri, "\"pagoMedio\":\"008\",", gaseosa))
                .andExpect(status().isCreated());
        JsonNode porPagar = leer("/api/tesoreria/cuentas?tipo=PAGAR");
        assertThat(porPagar.get("totalElements").asInt()).as("la pagada al contado no está pendiente").isEqualTo(1);
        JsonNode cp1 = porPagar.at("/content/0");
        assertThat(dec(cp1, "saldo")).isEqualByComparingTo("59.00");
        assertThat(cp1.get("vencimiento").asText()).isEqualTo("2027-01-09");
        assertThat(leer("/api/tesoreria/cuentas?tipo=PAGAR&pendientes=false").get("totalElements").asInt()).isEqualTo(2);

        // --- Venta al contado cobrada al emitir: el cobro queda registrado y la cuenta en cero
        JsonNode f1 = body(venta(cliente, "\"cobroMedio\":\"999\",\"cobroNumeroOperacion\":\"YP-77\",",
                linea(gaseosa, 2)).andExpect(status().isCreated()));
        JsonNode cobros = leer("/api/tesoreria/operaciones?tipo=COBRO");
        assertThat(cobros.get("totalElements").asInt()).isEqualTo(1);
        assertThat(cobros.at("/content/0/inmediata").asBoolean()).isTrue();
        assertThat(cobros.at("/content/0/medioDescripcion").asText()).contains("Yape");
        assertThat(dec(cobros.at("/content/0"), "total")).isEqualByComparingTo("16.52");
        // Al crédito no se cobra al emitir
        venta(cliente, "\"formaPago\":\"CREDITO\",\"cuotas\":[{\"monto\":16.52,\"fechaVencimiento\":\"2027-01-15\"}],"
                + "\"cobroMedio\":\"008\",", linea(gaseosa, 2)).andExpect(status().isBadRequest());

        // --- Venta al crédito en dos cuotas (33,04): cobro parcial, el saldo no se pasa
        JsonNode f2 = body(venta(cliente, "\"formaPago\":\"CREDITO\",\"cuotas\":[{\"monto\":13.04,\"fechaVencimiento\":\"2026-12-30\"},"
                + "{\"monto\":20,\"fechaVencimiento\":\"2027-01-30\"}],", linea(gaseosa, 4)).andExpect(status().isCreated()));
        JsonNode cuenta = leer("/api/tesoreria/cuentas?tipo=COBRAR").at("/content/0");
        assertThat(cuenta.get("referencia").asText()).isEqualTo("F001-00000002");
        assertThat(dec(cuenta, "saldo")).isEqualByComparingTo("33.04");
        long cuentaF2 = cuenta.get("id").asLong();
        String cobro = """
                {"tipo":"COBRO","fecha":"%s","medio":"003","numeroOperacion":"OP-123","aplicaciones":[{"cuentaId":%d,"monto":%s}]}""";
        enviar(post("/api/tesoreria/operaciones"), cobro.formatted("2026-12-16", cuentaF2, "1")).andExpect(status().isBadRequest());
        JsonNode parcial = body(enviar(post("/api/tesoreria/operaciones"), cobro.formatted(HOY, cuentaF2, "20"))
                .andExpect(status().isCreated()));
        assertThat(parcial.at("/operacion/comprobantes").asText()).isEqualTo("F001-00000002");
        enviar(post("/api/tesoreria/operaciones"), cobro.formatted(HOY, cuentaF2, "13.05")).andExpect(status().isBadRequest());
        JsonNode detalle = leer("/api/tesoreria/cuentas/" + cuentaF2);
        assertThat(dec(detalle.at("/cuenta"), "saldo")).isEqualByComparingTo("13.04");
        assertThat(dec(detalle.at("/vencimientos/0"), "pendiente")).isEqualByComparingTo("0");
        assertThat(detalle.get("operaciones")).hasSize(1);

        // --- Con un cobro vigente la venta no se anula; anulado el cobro, vuelve el saldo
        anular("/api/ventas/comprobantes/" + f2.get("id").asLong()).andExpect(status().isBadRequest());
        long idCobro = parcial.at("/operacion/id").asLong();
        anular("/api/tesoreria/operaciones/" + idCobro).andExpect(status().isOk());
        anular("/api/tesoreria/operaciones/" + idCobro).andExpect(status().isBadRequest());
        assertThat(dec(leer("/api/tesoreria/cuentas/" + cuentaF2).at("/cuenta"), "saldo")).isEqualByComparingTo("33.04");

        // --- Una nota de crédito abona la cuenta del comprobante que modifica
        enviar(post("/api/ventas/notas"), """
                {"comprobanteId":%d,"tipoComprobante":"07","serie":"FC01","fechaEmision":"%s","motivo":"04","sustento":"Descuento",
                 "lineas":[{"descripcion":"Descuento","afectacion":"10","cantidad":1,"precioUnitario":3.04}]}"""
                .formatted(f2.get("id").asLong(), HOY)).andExpect(status().isCreated());
        assertThat(dec(leer("/api/tesoreria/cuentas/" + cuentaF2).at("/cuenta"), "saldo")).isEqualByComparingTo("30.00");

        // --- Antigüedad al 10/01: la 1.ª cuota (10,00 tras la nota) lleva 11 días vencida; la 2.ª (20,00) por vencer
        JsonNode ant = leer("/api/tesoreria/antiguedad?tipo=COBRAR&corte=2027-01-10");
        assertThat(ant.get("filas")).hasSize(1);
        assertThat(dec(ant.at("/filas/0/tramos"), "d1a30")).isEqualByComparingTo("10.00");
        assertThat(dec(ant.at("/filas/0/tramos"), "porVencer")).isEqualByComparingTo("20.00");
        assertThat(ant.at("/filas/0/diasMaximoVencido").asLong()).isEqualTo(11);
        assertThat(dec(ant.at("/totales/0/tramos"), "total")).isEqualByComparingTo("30.00");

        // --- Anular la venta al contado anula también su cobro
        anular("/api/ventas/comprobantes/" + f1.get("id").asLong()).andExpect(status().isOk());
        assertThat(leer("/api/tesoreria/operaciones?tipo=COBRO&estado=VIGENTE").get("totalElements").asInt()).isZero();

        // --- Pago parcial de la compra al crédito
        long cuentaC1 = cp1.get("id").asLong();
        enviar(post("/api/tesoreria/operaciones"), """
                {"tipo":"PAGO","fecha":"%s","medio":"001","aplicaciones":[{"cuentaId":%d,"monto":50}]}"""
                .formatted(HOY, cuentaC1)).andExpect(status().isCreated());
        assertThat(dec(leer("/api/tesoreria/cuentas/" + cuentaC1).at("/cuenta"), "saldo")).isEqualByComparingTo("9.00");
        // Un pago no se aplica a una cuenta por cobrar
        enviar(post("/api/tesoreria/operaciones"), """
                {"tipo":"PAGO","fecha":"%s","medio":"001","aplicaciones":[{"cuentaId":%d,"monto":1}]}"""
                .formatted(HOY, cuentaF2)).andExpect(status().isBadRequest());

        // --- Registro de Ventas 14.1: la anulada en cero, la nota en negativo
        JsonNode rv = leer("/api/reportes/registro-ventas?periodo=2026-12");
        assertThat(rv.get("filas")).hasSize(3);
        assertThat(rv.at("/filas/0/estado").asText()).isEqualTo("ANULADO");
        assertThat(dec(rv.at("/filas/0"), "total")).isEqualByComparingTo("0");
        assertThat(dec(rv.at("/filas/2"), "total")).isEqualByComparingTo("-3.04");
        assertThat(rv.at("/filas/2/referenciaNumero").asInt()).isEqualTo(2);
        assertThat(dec(rv.at("/totales"), "total")).isEqualByComparingTo("30.00");
        MvcResult excel = mvc.perform(conEmpresa(get("/api/reportes/registro-ventas/excel?periodo=2026-12"), a))
                .andExpect(status().isOk()).andReturn();
        assertThat(excel.getResponse().getHeader("Content-Disposition")).contains("RegistroVentas_20131312955_202612.xlsx");
        try (var wb = new org.dhatim.fastexcel.reader.ReadableWorkbook(
                new java.io.ByteArrayInputStream(excel.getResponse().getContentAsByteArray()))) {
            assertThat(wb.getFirstSheet().read().size()).as("5 de título, encabezado, 3 filas y totales").isEqualTo(10);
        }
        JsonNode rc = leer("/api/reportes/registro-compras?periodo=2026-12");
        assertThat(rc.get("filas")).hasSize(2);
        assertThat(dec(rc.at("/totales"), "baseGravada")).isEqualByComparingTo("100.00");
        assertThat(dec(rc.at("/totales"), "igv")).isEqualByComparingTo("18.00");
        mvc.perform(conEmpresa(get("/api/reportes/registro-compras/excel?periodo=2026-12"), a)).andExpect(status().isOk());
        mvc.perform(conEmpresa(get("/api/reportes/registro-ventas?periodo=2027-01"), a)).andExpect(status().isBadRequest());

        // --- Resumen del día
        JsonNode r = leer("/api/reportes/resumen");
        assertThat(r.get("hoy").asText()).isEqualTo(HOY);
        assertThat(dec(r.at("/ventasHoy/0"), "monto")).as("33,04 − 3,04 de la nota").isEqualByComparingTo("30.00");
        assertThat(dec(r.at("/porCobrar/pendiente/0"), "total")).isEqualByComparingTo("30.00");
        assertThat(dec(r.at("/porPagar/pendiente/0"), "total")).isEqualByComparingTo("9.00");
        assertThat(dec(r.at("/pagosHoy/0"), "monto")).isEqualByComparingTo("50");

        // --- Permisos: Ventas cobra y ve lo suyo; no ve pagos ni registros. Almacén no paga.
        for (String u : List.of("VENDEDOR:vera", "ALMACEN:alan")) {
            enviar(post("/api/usuarios"), """
                    {"nombre":"Usuario %s","email":"%s@test.pe","password":"Inicial123",
                     "accesos":[{"empresaId":%d,"rol":"%s"}]}""".formatted(u, u.split(":")[1], a, u.split(":")[0]))
                    .andExpect(status().isCreated());
        }
        token = body(login("vera@test.pe", "Inicial123")).get("accessToken").asText();
        enviar(post("/api/tesoreria/operaciones"), cobro.formatted(HOY, cuentaF2, "5")).andExpect(status().isCreated());
        mvc.perform(conEmpresa(get("/api/tesoreria/cuentas?tipo=PAGAR"), a)).andExpect(status().isForbidden());
        mvc.perform(conEmpresa(get("/api/reportes/registro-ventas?periodo=2026-12"), a)).andExpect(status().isForbidden());
        assertThat(leer("/api/reportes/resumen").get("porPagar").isNull()).isTrue();
        token = body(login("alan@test.pe", "Inicial123")).get("accessToken").asText();
        enviar(post("/api/compras"), compra.formatted(proveedor, 3, pri, "\"pagoMedio\":\"008\",", gaseosa))
                .andExpect(status().isForbidden());
        enviar(post("/api/compras"), compra.formatted(proveedor, 3, pri, "", gaseosa)).andExpect(status().isCreated());
        mvc.perform(conEmpresa(get("/api/tesoreria/cuentas?tipo=COBRAR"), a)).andExpect(status().isForbidden());
    }

    private ResultActions venta(long cliente, String extra, String... lineas) throws Exception {
        return enviar(post("/api/ventas/comprobantes"),
                "{%s\"tipoComprobante\":\"01\",\"serie\":\"F001\",\"fechaEmision\":\"%s\",\"clienteId\":%d,\"almacenId\":%d,\"lineas\":[%s]}"
                        .formatted(extra, HOY, cliente, pri, String.join(",", lineas)));
    }

    private static String linea(long producto, int cantidad) {
        return "{\"productoId\":%d,\"cantidad\":%d}".formatted(producto, cantidad);
    }

    private ResultActions anular(String ruta) throws Exception {
        long version = leer(ruta).get("version").asLong();
        return enviar(post(ruta + "/anulacion"), "{\"motivo\":\"Emitido por error\",\"version\":%d}".formatted(version));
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
