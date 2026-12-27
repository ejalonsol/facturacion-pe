package pe.facturacion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManagerFactory;
import org.flywaydb.core.Flyway;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import pe.facturacion.catalogo.dominio.ImagenContenido;
import pe.facturacion.catalogo.dominio.ProductoImagen;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Maestros contra el MySQL local (esquema facturacion_test, se recrea al arrancar el contexto):
 * aislamiento entre empresas, imágenes, conflictos de edición, permisos por rol e importación CSV.
 * Ejecutar con: mvn test -Dexcluded.groups=none
 */
@Tag("integration")
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class MaestrosIntegrationTest {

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

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13, 'I', 'H', 'D', 'R'};

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EntityManagerFactory emf;

    private String token;

    @Test
    void maestrosAisladosPorEmpresaConImagenesPermisosEImportacion() throws Exception {
        token = body(login("super@test.pe", "Prueba12345")).get("accessToken").asText();
        long a = crearEmpresa("20131312955", "Andina SAC");
        long b = crearEmpresa("20100070970", "Bodega Sur SAC");

        // --- Sin empresa activa: los maestros la exigen
        mvc.perform(get("/api/productos").header("Authorization", "Bearer " + token)).andExpect(status().isBadRequest());

        // --- Categoría y producto sin imágenes en la empresa A
        long bebidas = body(enviar(post("/api/categorias"), a, "{\"nombre\":\"Bebidas\"}").andExpect(status().isCreated())).get("id").asLong();
        JsonNode producto = body(enviar(post("/api/productos"), a, """
                {"codigo":"gas-500","descripcion":"Gaseosa 500 ml","categoriaId":%d,"unidad":"NIU",
                 "afectacion":"10","controlaStock":true,"stockMinimo":12}""".formatted(bebidas))
                .andExpect(status().isCreated()));
        long p = producto.get("id").asLong();
        assertThat(producto.get("codigo").asText()).isEqualTo("GAS-500");
        assertThat(producto.get("imagenes")).isEmpty();
        assertThat(producto.at("/categoria/nombre").asText()).isEqualTo("Bebidas");

        // Código repetido: 409
        enviar(post("/api/productos"), a, """
                {"codigo":"GAS-500","descripcion":"Otra","unidad":"NIU","afectacion":"10"}""")
                .andExpect(status().isConflict());

        // --- Imágenes: 3 como máximo; la cuarta, 409; un PDF renombrado, 400
        long[] img = new long[3];
        for (int i = 0; i < 3; i++) img[i] = body(subir(p, a, "foto" + i + ".png", png(i)).andExpect(status().isCreated())).get("id").asLong();
        subir(p, a, "foto4.png", png(4)).andExpect(status().isConflict());
        subir(p, a, "factura.jpg", "%PDF-1.7 no es una imagen".getBytes(StandardCharsets.US_ASCII)).andExpect(status().isBadRequest());

        // Se sirve con su tipo y ETag; con If-None-Match responde 304
        MvcResult archivo = mvc.perform(conEmpresa(get("/api/productos/%d/imagenes/%d".formatted(p, img[0])), a))
                .andExpect(status().isOk()).andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff")).andReturn();
        String etag = archivo.getResponse().getHeader("ETag");
        assertThat(archivo.getResponse().getContentAsByteArray()).isEqualTo(png(0));
        mvc.perform(conEmpresa(get("/api/productos/%d/imagenes/%d".formatted(p, img[0])), a).header("If-None-Match", etag))
                .andExpect(status().isNotModified());

        // Intercambiar la 1 y la 2
        JsonNode reordenado = body(enviar(put("/api/productos/%d/imagenes/orden".formatted(p)), a,
                "{\"ids\":[%d,%d,%d]}".formatted(img[1], img[0], img[2])).andExpect(status().isOk()));
        assertThat(reordenado.at("/imagenes/0/id").asLong()).isEqualTo(img[1]);
        assertThat(reordenado.at("/imagenes/1/id").asLong()).isEqualTo(img[0]);

        // Borrar la principal: las demás quedan 1 y 2
        JsonNode trasBorrar = body(mvc.perform(conEmpresa(delete("/api/productos/%d/imagenes/%d".formatted(p, img[1])), a))
                .andExpect(status().isOk()).andReturn());
        assertThat(trasBorrar.get("imagenes")).hasSize(2);
        assertThat(trasBorrar.at("/imagenes/0/id").asLong()).isEqualTo(img[0]);
        assertThat(trasBorrar.at("/imagenes/1/orden").asInt()).isEqualTo(2);

        // El listado trae la miniatura principal sin leer ninguna imagen ni su contenido
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        JsonNode lista = body(mvc.perform(conEmpresa(get("/api/productos"), a)).andExpect(status().isOk()).andReturn());
        assertThat(lista.at("/content/0/imagenPrincipalId").asLong()).isEqualTo(img[0]);
        assertThat(stats.getEntityStatistics(ImagenContenido.class.getName()).getLoadCount()).isZero();
        assertThat(stats.getEntityStatistics(ProductoImagen.class.getName()).getLoadCount()).isZero();

        // --- Conflicto de edición: dos ediciones con la misma versión, la segunda 409
        long version = producto.get("version").asLong();
        String edicion = """
                {"codigo":"GAS-500","descripcion":"%s","categoriaId":%d,"unidad":"NIU","afectacion":"10",
                 "controlaStock":true,"version":%d}""";
        enviar(put("/api/productos/" + p), a, edicion.formatted("Gaseosa 500", bebidas, version)).andExpect(status().isOk());
        enviar(put("/api/productos/" + p), a, edicion.formatted("Gaseosa medio litro", bebidas, version)).andExpect(status().isConflict());

        // --- Aislamiento: desde la empresa B no se ve ni se toca nada de A
        mvc.perform(conEmpresa(get("/api/productos/" + p), b)).andExpect(status().isNotFound());
        mvc.perform(conEmpresa(get("/api/categorias/" + bebidas), b)).andExpect(status().isNotFound());
        mvc.perform(conEmpresa(get("/api/productos/%d/imagenes/%d".formatted(p, img[0])), b)).andExpect(status().isNotFound());
        enviar(put("/api/productos/" + p), b, edicion.formatted("Robo", bebidas, version + 1)).andExpect(status().isNotFound());
        assertThat(body(mvc.perform(conEmpresa(get("/api/productos"), b)).andReturn()).get("totalElements").asInt()).isZero();
        // En B, el mismo código y nombre de categoría son libres
        enviar(post("/api/categorias"), b, "{\"nombre\":\"Bebidas\"}").andExpect(status().isCreated());
        enviar(post("/api/productos"), b, """
                {"codigo":"GAS-500","descripcion":"Gaseosa","unidad":"NIU","afectacion":"10"}""")
                .andExpect(status().isCreated());

        // Una categoría con productos no se borra
        mvc.perform(conEmpresa(delete("/api/categorias/" + bebidas), a)).andExpect(status().isConflict());

        // --- Permisos: un vendedor ve el catálogo pero no lo edita; sí crea clientes
        enviar(post("/api/usuarios"), null, """
                {"nombre":"Vera Vendedora","email":"vera@test.pe","password":"Inicial123",
                 "accesos":[{"empresaId":%d,"rol":"VENDEDOR"}]}""".formatted(a)).andExpect(status().isCreated());
        String tokenSuper = token;
        token = body(login("vera@test.pe", "Inicial123")).get("accessToken").asText();
        mvc.perform(conEmpresa(get("/api/productos"), a)).andExpect(status().isOk());
        enviar(post("/api/productos"), a, """
                {"codigo":"X1","descripcion":"X","unidad":"NIU","afectacion":"10"}""").andExpect(status().isForbidden());
        enviar(post("/api/proveedores"), a, """
                {"tipoDocumento":"6","numeroDocumento":"20100070970","nombre":"Bodega Sur SAC"}""").andExpect(status().isForbidden());
        enviar(post("/api/clientes"), a, """
                {"tipoDocumento":"6","numeroDocumento":"20100070970","nombre":"Bodega Sur SAC","email":"compras@sur.pe"}""")
                .andExpect(status().isCreated());
        enviar(post("/api/clientes"), a, """
                {"tipoDocumento":"6","numeroDocumento":"20100070970","nombre":"Repetido"}""").andExpect(status().isConflict());
        enviar(post("/api/clientes"), a, """
                {"tipoDocumento":"1","numeroDocumento":"1234567","nombre":"DNI corto"}""").andExpect(status().isBadRequest());
        enviar(post("/api/series"), a, "{\"tipoComprobante\":\"01\",\"serie\":\"F001\",\"ultimoCorrelativo\":0}")
                .andExpect(status().isForbidden());
        token = tokenSuper;

        // --- Series y tipo de cambio
        enviar(post("/api/series"), a, "{\"tipoComprobante\":\"01\",\"serie\":\"f001\",\"ultimoCorrelativo\":120}")
                .andExpect(status().isCreated());
        enviar(post("/api/series"), a, "{\"tipoComprobante\":\"01\",\"serie\":\"F001\",\"ultimoCorrelativo\":0}")
                .andExpect(status().isConflict());
        enviar(post("/api/series"), a, "{\"tipoComprobante\":\"03\",\"serie\":\"F001\",\"ultimoCorrelativo\":0}")
                .andExpect(status().isBadRequest());
        enviar(post("/api/tipos-cambio"), a, "{\"fecha\":\"2026-12-01\",\"compra\":3.712,\"venta\":3.725}")
                .andExpect(status().isCreated());
        mvc.perform(conEmpresa(get("/api/tipos-cambio/2026-12-01"), a)).andExpect(status().isOk());
        mvc.perform(conEmpresa(get("/api/tipos-cambio/2026-12-01"), b)).andExpect(status().isNotFound());

        // --- Importación CSV: con un error no importa nada y lo informa por fila
        String conError = """
                codigo;descripcion;categoria;unidad;afectacion;controla_stock;stock_minimo
                AGU-1;Agua 625 ml;Bebidas;NIU;Gravado;sí;24
                SNK-1;Papas fritas;Snacks;Caja grande;10;si;
                """;
        JsonNode informe = body(importar("/api/productos/importacion/validar", a, conError).andExpect(status().isOk()));
        assertThat(informe.get("errores")).hasSize(1);
        assertThat(informe.at("/errores/0/fila").asInt()).isEqualTo(3);
        JsonNode rechazado = body(importar("/api/productos/importacion?actualizarExistentes=true", a, conError).andExpect(status().isOk()));
        assertThat(rechazado.get("importados").asInt()).isZero();
        assertThat(body(mvc.perform(conEmpresa(get("/api/productos"), a)).andReturn()).get("totalElements").asInt()).isEqualTo(1);

        String correcto = conError.replace("Caja grande", "Unidad") + "GAS-500;Gaseosa 500 ml (actualizada);Bebidas;NIU;10;si;12\n";
        JsonNode ok = body(importar("/api/productos/importacion?actualizarExistentes=true", a, correcto).andExpect(status().isOk()));
        assertThat(ok.get("errores")).isEmpty();
        assertThat(ok.get("importados").asInt()).isEqualTo(3);
        assertThat(ok.get("existentes").asInt()).isEqualTo(1);
        assertThat(ok.get("categoriasNuevas").get(0).asText()).isEqualTo("Snacks");
        assertThat(body(mvc.perform(conEmpresa(get("/api/productos"), a)).andReturn()).get("totalElements").asInt()).isEqualTo(3);
    }

    private static byte[] png(int variante) {
        byte[] b = java.util.Arrays.copyOf(PNG, PNG.length + 1);
        b[PNG.length] = (byte) variante;
        return b;
    }

    private long crearEmpresa(String ruc, String razon) throws Exception {
        return body(enviar(post("/api/empresas"), null, "{\"ruc\":\"%s\",\"razonSocial\":\"%s\"}".formatted(ruc, razon))
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private MockHttpServletRequestBuilder conEmpresa(MockHttpServletRequestBuilder r, Long empresa) {
        r.header("Authorization", "Bearer " + token);
        if (empresa != null) r.header("X-Empresa-Id", empresa);
        return r;
    }

    private ResultActions enviar(MockHttpServletRequestBuilder r, Long empresa, String cuerpo) throws Exception {
        return mvc.perform(conEmpresa(r, empresa).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private ResultActions subir(long producto, long empresa, String nombre, byte[] bytes) throws Exception {
        MockMultipartHttpServletRequestBuilder r = multipart("/api/productos/%d/imagenes".formatted(producto))
                .file(new MockMultipartFile("archivo", nombre, "image/png", bytes));
        return mvc.perform(conEmpresa(r, empresa));
    }

    private ResultActions importar(String ruta, long empresa, String csv) throws Exception {
        MockMultipartHttpServletRequestBuilder r = multipart(ruta)
                .file(new MockMultipartFile("archivo", "productos.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)));
        return mvc.perform(conEmpresa(r, empresa));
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
