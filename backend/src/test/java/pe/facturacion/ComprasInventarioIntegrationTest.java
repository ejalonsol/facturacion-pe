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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Compras e inventario contra el MySQL local (esquema facturacion_test, se recrea al arrancar el contexto):
 * precio de venta fijado por la compra, costo promedio ponderado, transferencias, movimientos con fecha
 * anterior, stock negativo, anulaciones, cierre de mes, permisos y aislamiento entre empresas.
 * Ejecutar con: mvn test -Dexcluded.groups=none
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class ComprasInventarioIntegrationTest {

    @TestConfiguration
    static class LimpiarBase {
        @Bean
        FlywayMigrationStrategy limpiarYMigrar() {
            return (Flyway f) -> {
                f.clean();
                f.migrate();
            };
        }
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String token;
    private long a;

    @Test
    void comprasFijanPrecioYValorizanElKardexAPromedioPonderado() throws Exception {
        token = body(login("super@test.pe", "Prueba12345")).get("accessToken").asText();
        a = crearEmpresa("20131312955", "Andina SAC");
        long b = crearEmpresa("20100070970", "Bodega Sur SAC");

        long pri = id(enviar(post("/api/almacenes"), "{\"codigo\":\"PRI\",\"nombre\":\"Principal\"}"));
        long sec = id(enviar(post("/api/almacenes"), "{\"codigo\":\"SEC\",\"nombre\":\"Secundario\"}"));
        long proveedor = id(enviar(post("/api/proveedores"),
                "{\"tipoDocumento\":\"6\",\"numeroDocumento\":\"20100070970\",\"nombre\":\"Distribuidora SAC\"}"));
        long gaseosa = id(enviar(post("/api/productos"),
                "{\"codigo\":\"GAS-500\",\"descripcion\":\"Gaseosa 500 ml\",\"unidad\":\"NIU\",\"afectacion\":\"10\",\"controlaStock\":true,\"stockMinimo\":12}"));
        long agua = id(enviar(post("/api/productos"),
                "{\"codigo\":\"AGU-1\",\"descripcion\":\"Agua\",\"unidad\":\"NIU\",\"afectacion\":\"10\",\"controlaStock\":true}"));
        long flete = id(enviar(post("/api/productos"),
                "{\"codigo\":\"FLETE\",\"descripcion\":\"Flete\",\"unidad\":\"ZZ\",\"afectacion\":\"10\"}"));
        assertThat(leer("/api/productos/" + gaseosa).get("precioVenta").isNull()).as("sin compras no hay precio").isTrue();
        assertThat(dec(leer("/api/compras/parametros"), "margenVenta")).isEqualByComparingTo("40");

        // --- Compra 1: 10 a S/ 5,00 con IGV → base 42,37, IGV 7,63 (crédito fiscal); el costo es el precio
        //     con IGV, 5, sin recalcular; precio propuesto 5,00 × 1,40 = 7,00
        JsonNode c1 = body(compra(proveedor, "01", "F001", 1, "2026-12-02", pri, null,
                "{\"productoId\":%d,\"cantidad\":10,\"precioUnitario\":5.00}".formatted(gaseosa)).andExpect(status().isCreated()));
        assertThat(dec(c1, "total")).isEqualByComparingTo("50.00");
        assertThat(dec(c1, "totalBase")).isEqualByComparingTo("42.37");
        assertThat(dec(c1, "totalIgv")).isEqualByComparingTo("7.63");
        assertThat(dec(c1.at("/lineas/0"), "costoUnitario")).isEqualByComparingTo("5");
        assertThat(dec(leer("/api/productos/" + gaseosa), "precioVenta")).isEqualByComparingTo("7.00");

        // --- Compra 2: 10 a S/ 7,00 (costo 7) con precio de venta escrito a mano, y un servicio sin stock
        JsonNode c2 = body(compra(proveedor, "01", "F001", 2, "2026-12-05", pri, null,
                "{\"productoId\":%d,\"cantidad\":10,\"precioUnitario\":7.00,\"precioVenta\":12}".formatted(gaseosa),
                "{\"productoId\":%d,\"cantidad\":1,\"precioUnitario\":23.60}".formatted(flete)).andExpect(status().isCreated()));
        assertThat(dec(leer("/api/productos/" + gaseosa), "precioVenta")).isEqualByComparingTo("12");
        assertThat(dec(leer("/api/productos/" + flete), "precioVenta")).isEqualByComparingTo("33.04");
        JsonNode stockPri = stock(pri, gaseosa);
        assertThat(dec(stockPri, "cantidad")).isEqualByComparingTo("20");
        assertThat(dec(stockPri, "costoPromedio")).as("(50 + 70) / 20").isEqualByComparingTo("6");
        assertThat(dec(stockPri, "valor")).isEqualByComparingTo("120.00");
        assertThat(stockPri.get("bajoMinimo").asBoolean()).isFalse();
        compra(proveedor, "01", "F001", 2, "2026-12-05", pri, null,
                "{\"productoId\":%d,\"cantidad\":1,\"precioUnitario\":1}".formatted(gaseosa)).andExpect(status().isConflict());

        // --- Transferencia de 5 al costo promedio (6)
        enviar(post("/api/inventario/transferencias"), """
                {"fecha":"2026-12-06","almacenId":%d,"almacenDestinoId":%d,"lineas":[{"productoId":%d,"cantidad":5}]}"""
                .formatted(pri, sec, gaseosa)).andExpect(status().isCreated());
        assertThat(dec(stock(sec, gaseosa), "costoPromedio")).isEqualByComparingTo("6");
        assertThat(dec(stock(pri, gaseosa), "valor")).isEqualByComparingTo("90.00");

        // --- Saldo inicial con fecha anterior: recalcula el principal y lleva el costo nuevo al secundario
        //     10×3 + 10×5 + 10×7 = 150 / 30 = 5; salen 5 a 5 → quedan 25 por 125
        enviar(post("/api/inventario/ajustes"), """
                {"fecha":"2026-12-01","almacenId":%d,"operacion":"16","sentido":"ENTRADA",
                 "lineas":[{"productoId":%d,"cantidad":10,"costoUnitario":3}]}""".formatted(pri, gaseosa))
                .andExpect(status().isCreated());
        assertThat(dec(stock(pri, gaseosa), "cantidad")).isEqualByComparingTo("25");
        assertThat(dec(stock(pri, gaseosa), "valor")).isEqualByComparingTo("125.00");
        assertThat(dec(stock(sec, gaseosa), "costoPromedio")).as("la transferencia tomó el costo nuevo").isEqualByComparingTo("5");
        assertThat(dec(stock(sec, gaseosa), "valor")).isEqualByComparingTo("25.00");

        // --- Kardex 13.1
        JsonNode k = leer("/api/inventario/kardex?productoId=%d&almacenId=%d&desde=2026-12-01&hasta=2026-12-31".formatted(gaseosa, pri));
        assertThat(k.get("filas")).hasSize(4);
        assertThat(k.at("/filas/1/referencia").asText()).isEqualTo("01 F001-00000001");
        assertThat(dec(k.at("/totalEntradas"), "cantidad")).isEqualByComparingTo("30");
        assertThat(dec(k.at("/totalSalidas"), "total")).isEqualByComparingTo("25.00");
        assertThat(dec(k.at("/saldoFinal"), "total")).isEqualByComparingTo("125.00");
        JsonNode kDesde = leer("/api/inventario/kardex?productoId=%d&almacenId=%d&desde=2026-12-03&hasta=2026-12-31".formatted(gaseosa, pri));
        assertThat(dec(kDesde.at("/saldoInicial"), "total")).isEqualByComparingTo("80.00");

        // --- Dólares: hace falta el tipo de cambio del día; el costo es el precio con IGV en soles
        compra(proveedor, "01", "F002", 1, "2026-12-03", pri, "USD",
                "{\"productoId\":%d,\"cantidad\":1,\"precioUnitario\":1.00}".formatted(agua)).andExpect(status().isBadRequest());
        enviar(post("/api/tipos-cambio"), "{\"fecha\":\"2026-12-03\",\"compra\":3.790,\"venta\":3.800}").andExpect(status().isCreated());
        JsonNode usd = body(compra(proveedor, "01", "F002", 1, "2026-12-03", pri, "USD",
                "{\"productoId\":%d,\"cantidad\":1,\"precioUnitario\":1.00}".formatted(agua)).andExpect(status().isCreated()));
        assertThat(dec(usd.at("/lineas/0"), "costoUnitario")).as("1,00 USD × 3,800").isEqualByComparingTo("3.8");
        assertThat(dec(leer("/api/productos/" + agua), "precioVenta")).as("1,00 × 3,8 × 1,4").isEqualByComparingTo("5.32");
        JsonNode boleta = body(compra(proveedor, "03", "B001", 5, "2026-12-04", pri, null,
                "{\"productoId\":%d,\"cantidad\":2,\"precioUnitario\":1.18}".formatted(agua)).andExpect(status().isCreated()));
        assertThat(dec(boleta, "totalIgv")).isZero();
        assertThat(dec(boleta.at("/lineas/0"), "costoUnitario")).isEqualByComparingTo("1.18");

        // --- Valorización a una fecha
        JsonNode v4 = leer("/api/inventario/valorizacion?fecha=2026-12-04&almacenId=" + pri);
        assertThat(v4.get("filas")).hasSize(2);
        assertThat(dec(v4, "total")).as("gaseosa 80 + agua 3,80 + 2,36").isEqualByComparingTo("86.16");
        assertThat(dec(leer("/api/inventario/valorizacion?fecha=2026-12-26"), "total")).isEqualByComparingTo("156.16");
        // Por categoría: estos productos no tienen; «ninguna» los trae todos, una categoría cualquiera ninguno
        assertThat(dec(leer("/api/inventario/valorizacion?fecha=2026-12-26&categoria=ninguna"), "total")).isEqualByComparingTo("156.16");
        assertThat(leer("/api/inventario/valorizacion?fecha=2026-12-26&categoria=999999").get("filas")).isEmpty();
        mvc.perform(conEmpresa(get("/api/inventario/valorizacion?fecha=2026-12-26&categoria=abc"), a)).andExpect(status().isBadRequest());

        // --- Stock negativo: no se permite
        enviar(post("/api/inventario/ajustes"), """
                {"fecha":"2026-12-07","almacenId":%d,"operacion":"13","sentido":"SALIDA","lineas":[{"productoId":%d,"cantidad":30}]}"""
                .formatted(pri, gaseosa)).andExpect(status().isBadRequest());
        enviar(post("/api/inventario/ajustes"), """
                {"fecha":"2026-12-07","almacenId":%d,"operacion":"16","sentido":"SALIDA","lineas":[{"productoId":%d,"cantidad":1}]}"""
                .formatted(pri, gaseosa)).andExpect(status().isBadRequest());

        // --- Anular la compra 1: el principal se recalcula (10×3 + 10×7 = 100 / 20 = 5)
        anular("/api/compras/" + c1.get("id").asLong()).andExpect(status().isOk());
        assertThat(dec(stock(pri, gaseosa), "valor")).isEqualByComparingTo("75.00");
        anular("/api/compras/" + c1.get("id").asLong()).andExpect(status().isConflict());
        // Mermas por todo lo que queda; luego anular la compra 2 dejaría el stock en negativo
        enviar(post("/api/inventario/ajustes"), """
                {"fecha":"2026-12-07","almacenId":%d,"operacion":"13","sentido":"SALIDA","lineas":[{"productoId":%d,"cantidad":15}]}"""
                .formatted(pri, gaseosa)).andExpect(status().isCreated());
        assertThat(dec(stock(pri, gaseosa), "cantidad")).isZero();
        anular("/api/compras/" + c2.get("id").asLong()).andExpect(status().isBadRequest());
        assertThat(leer("/api/compras/" + c2.get("id").asLong()).get("estado").asText()).isEqualTo("REGISTRADA");

        // --- Cierre mensual: en orden; un mes cerrado no admite movimientos
        assertThat(leer("/api/inventario/periodos").get("cerradoHasta").isNull()).isTrue();
        enviar(post("/api/inventario/periodos/cierre"), "{\"mes\":\"2026-11\"}").andExpect(status().isOk());
        enviar(post("/api/inventario/periodos/cierre"), "{\"mes\":\"2026-10\"}").andExpect(status().isConflict());
        assertThat(leer("/api/inventario/periodos").get("siguienteACerrar").asText()).isEqualTo("2026-12");
        enviar(post("/api/inventario/ajustes"), """
                {"fecha":"2026-11-30","almacenId":%d,"operacion":"16","sentido":"ENTRADA","lineas":[{"productoId":%d,"cantidad":1,"costoUnitario":1}]}"""
                .formatted(pri, agua)).andExpect(status().isBadRequest());
        enviar(post("/api/inventario/periodos/reapertura"), "{\"mes\":\"2026-11\"}").andExpect(status().isOk());

        // --- Aislamiento: otra empresa no ve la compra ni el stock
        mvc.perform(conEmpresa(get("/api/compras/" + c2.get("id").asLong()), b)).andExpect(status().isNotFound());
        assertThat(body(mvc.perform(conEmpresa(get("/api/inventario/stock"), b)).andReturn()).get("totalElements").asInt()).isZero();

        // --- Permisos: Ventas ve cantidades pero no costos, compras ni kardex
        enviar(post("/api/usuarios"), """
                {"nombre":"Vera Vendedora","email":"vera@test.pe","password":"Inicial123",
                 "accesos":[{"empresaId":%d,"rol":"VENDEDOR"}]}""".formatted(a)).andExpect(status().isCreated());
        token = body(login("vera@test.pe", "Inicial123")).get("accessToken").asText();
        JsonNode suStock = stock(sec, gaseosa);
        assertThat(dec(suStock, "cantidad")).isEqualByComparingTo("5");
        assertThat(suStock.get("costoPromedio").isNull()).isTrue();
        assertThat(suStock.get("valor").isNull()).isTrue();
        mvc.perform(conEmpresa(get("/api/compras"), a)).andExpect(status().isForbidden());
        mvc.perform(conEmpresa(get("/api/inventario/valorizacion?fecha=2026-12-26"), a)).andExpect(status().isForbidden());
        enviar(post("/api/inventario/periodos/cierre"), "{\"mes\":\"2026-11\"}").andExpect(status().isForbidden());
    }

    private ResultActions compra(long proveedor, String tipo, String serie, int numero, String fecha, long almacen,
                                 String moneda, String... lineas) throws Exception {
        return enviar(post("/api/compras"), """
                {"proveedorId":%d,"tipoComprobante":"%s","serie":"%s","numero":%d,"fechaEmision":"%s","almacenId":%d,
                 "moneda":%s,"lineas":[%s]}""".formatted(proveedor, tipo, serie, numero, fecha, almacen,
                moneda == null ? "null" : "\"" + moneda + "\"", String.join(",", lineas)));
    }

    private ResultActions anular(String ruta) throws Exception {
        return enviar(post(ruta + "/anulacion"), "{\"motivo\":\"Registrada por error\"}");
    }

    private JsonNode stock(long almacen, long producto) throws Exception {
        for (JsonNode f : leer("/api/inventario/stock?size=100&almacenId=" + almacen).get("content")) {
            if (f.at("/producto/id").asLong() == producto) return f;
        }
        throw new AssertionError("Sin stock del producto " + producto + " en el almacén " + almacen);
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
        return json.readTree(r.getResponse().getContentAsString());
    }
}
