package pe.facturacion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Recorrido completo contra el MySQL local (esquema facturacion_test, se recrea en cada ejecución).
 * Ejecutar con: mvn test -Dexcluded.groups=none
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class AuthFlowIntegrationTest {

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
    @Autowired JdbcTemplate jdbc;

    @Test
    void recorridoDeSuperadminAdminYVendedor() throws Exception {
        // Sin sesión: 401
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());

        // Login del superadministrador inicial
        MvcResult login = login("super@test.pe", "Prueba12345", 200);
        JsonNode sesion = body(login);
        String superToken = sesion.get("accessToken").asText();
        assertThat(sesion.at("/usuario/superadmin").asBoolean()).isTrue();
        assertThat(sesion.at("/usuario/debeCambiarClave").asBoolean()).isTrue();

        // RUC con dígito verificador incorrecto: 400
        mvc.perform(post("/api/empresas").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ruc\":\"20131312956\",\"razonSocial\":\"Mal SAC\"}"))
                .andExpect(status().isBadRequest());

        // Crear empresa
        JsonNode empresa = body(mvc.perform(post("/api/empresas").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ruc\":\"20131312955\",\"razonSocial\":\"Comercial Andina SAC\"}"))
                .andExpect(status().isCreated()).andReturn());
        long empresaId = empresa.get("id").asLong();

        // Crear un vendedor en esa empresa
        String nuevo = """
                {"nombre":"Luis Vendedor","email":"luis@test.pe","password":"Inicial123",
                 "accesos":[{"empresaId":%d,"rol":"VENDEDOR"}]}""".formatted(empresaId);
        JsonNode vendedor = body(mvc.perform(post("/api/usuarios").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON).content(nuevo))
                .andExpect(status().isCreated()).andReturn());
        assertThat(vendedor.at("/accesos/0/rol").asText()).isEqualTo("VENDEDOR");

        // Email repetido: 409
        mvc.perform(post("/api/usuarios").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON).content(nuevo))
                .andExpect(status().isConflict());

        // El vendedor entra y ve solo su empresa
        MvcResult loginV = login("luis@test.pe", "Inicial123", 200);
        JsonNode sesionV = body(loginV);
        String vToken = sesionV.get("accessToken").asText();
        assertThat(sesionV.get("empresas")).hasSize(1);

        // No puede gestionar usuarios ni empresas
        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + vToken)
                        .header("X-Empresa-Id", empresaId))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/empresas").header("Authorization", "Bearer " + vToken))
                .andExpect(status().isForbidden());
        // Ni entrar a una empresa ajena
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + vToken)
                        .header("X-Empresa-Id", empresaId + 999))
                .andExpect(status().isForbidden());

        // Refresh: rota el token; reutilizar el viejo cierra todas sus sesiones
        Cookie rt = loginV.getResponse().getCookie("rt");
        assertThat(rt).isNotNull();
        MvcResult r1 = mvc.perform(post("/api/auth/refresh").cookie(rt)).andExpect(status().isOk()).andReturn();
        Cookie rt2 = r1.getResponse().getCookie("rt");
        assertThat(rt2.getValue()).isNotEqualTo(rt.getValue());
        mvc.perform(post("/api/auth/refresh").cookie(rt)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh").cookie(rt2)).andExpect(status().isUnauthorized());

        // Cambio de contraseña
        mvc.perform(post("/api/auth/cambiar-clave").header("Authorization", "Bearer " + vToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actual\":\"Inicial123\",\"nueva\":\"NuevaClave456\"}"))
                .andExpect(status().isNoContent());
        login("luis@test.pe", "Inicial123", 401);
        login("luis@test.pe", "NuevaClave456", 200);

        // El superadministrador lo desactiva: ya no puede entrar
        String desactivar = """
                {"nombre":"Luis Vendedor","email":"luis@test.pe","activo":false,
                 "accesos":[{"empresaId":%d,"rol":"VENDEDOR"}]}""".formatted(empresaId);
        mvc.perform(put("/api/usuarios/" + vendedor.get("id").asLong())
                        .header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON).content(desactivar))
                .andExpect(status().isOk());
        login("luis@test.pe", "NuevaClave456", 403);
    }

    @Test
    void versionAislamientoRevocacionYAuditoria() throws Exception {
        String superToken = body(login("super@test.pe", "Prueba12345", 200)).get("accessToken").asText();
        long a = crearEmpresa(superToken, "20100070970", "Empresa A SAC");
        long b = crearEmpresa(superToken, "20601234565", "Empresa B SAC");

        // ADMIN de la empresa A
        JsonNode admin = body(mvc.perform(post("/api/usuarios").header("Authorization", "Bearer " + superToken)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"nombre":"Ana Admin","email":"ana.admin@test.pe","password":"Inicial123",
                                 "accesos":[{"empresaId":%d,"rol":"ADMIN"}]}""".formatted(a)))
                .andExpect(status().isCreated()).andReturn());
        String adminToken = body(login("ana.admin@test.pe", "Inicial123", 200)).get("accessToken").asText();

        // Aislamiento: no puede abrir la empresa B, ni trabajando en A ni pidiendo entrar en B
        mvc.perform(get("/api/empresas/" + b).header("Authorization", "Bearer " + adminToken)
                .header("X-Empresa-Id", a)).andExpect(status().isForbidden());
        mvc.perform(get("/api/empresas/" + b).header("Authorization", "Bearer " + adminToken)
                .header("X-Empresa-Id", b)).andExpect(status().isForbidden());

        // Bloqueo optimista: dos ediciones sobre la misma versión, la segunda recibe 409
        JsonNode empresaA = body(mvc.perform(get("/api/empresas/" + a).header("Authorization", "Bearer " + adminToken)
                .header("X-Empresa-Id", a)).andExpect(status().isOk()).andReturn());
        long version = empresaA.get("version").asLong();
        String edicion = """
                {"ruc":"20100070970","razonSocial":"%s","version":%d}""";
        JsonNode editada = body(mvc.perform(put("/api/empresas/" + a).header("Authorization", "Bearer " + adminToken)
                        .header("X-Empresa-Id", a).contentType(MediaType.APPLICATION_JSON)
                        .content(edicion.formatted("Empresa A Editada SAC", version)))
                .andExpect(status().isOk()).andReturn());
        assertThat(editada.get("version").asLong()).isEqualTo(version + 1);
        mvc.perform(put("/api/empresas/" + a).header("Authorization", "Bearer " + adminToken)
                        .header("X-Empresa-Id", a).contentType(MediaType.APPLICATION_JSON)
                        .content(edicion.formatted("Cambio perdido SAC", version)))
                .andExpect(status().isConflict());

        // El ADMIN crea un vendedor; la auditoría registra quién lo creó
        String pepe = """
                {"nombre":"Pepe","email":"pepe@test.pe","password":"Inicial123","activo":%s,
                 "accesos":[{"empresaId":%d,"rol":"VENDEDOR"}]}""";
        JsonNode vendedor = body(mvc.perform(post("/api/usuarios").header("Authorization", "Bearer " + adminToken)
                        .header("X-Empresa-Id", a).contentType(MediaType.APPLICATION_JSON)
                        .content(pepe.formatted("true", a)))
                .andExpect(status().isCreated()).andReturn());
        Long creadoPor = jdbc.queryForObject("select creado_por from usuario where email = 'pepe@test.pe'", Long.class);
        assertThat(creadoPor).isEqualTo(admin.get("id").asLong());

        // Al desactivarlo, el evento cierra sus sesiones: su refresh token deja de valer
        Cookie rt = login("pepe@test.pe", "Inicial123", 200).getResponse().getCookie("rt");
        mvc.perform(put("/api/usuarios/" + vendedor.get("id").asLong())
                        .header("Authorization", "Bearer " + adminToken).header("X-Empresa-Id", a)
                        .contentType(MediaType.APPLICATION_JSON).content(pepe.formatted("false", a)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/refresh").cookie(rt)).andExpect(status().isUnauthorized());
    }

    private long crearEmpresa(String token, String ruc, String razon) throws Exception {
        return body(mvc.perform(post("/api/empresas").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ruc\":\"%s\",\"razonSocial\":\"%s\"}".formatted(ruc, razon)))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
    }

    private MvcResult login(String email, String password, int esperado) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().is(esperado)).andReturn();
    }

    private JsonNode body(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString());
    }
}
