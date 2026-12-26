package pe.facturacion.usuario.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.aplicacion.EmpresaResumen;
import pe.facturacion.usuario.aplicacion.DatosUsuario.AsignacionRol;
import pe.facturacion.usuario.dominio.CredencialesRevocadas;
import pe.facturacion.usuario.dominio.Usuario;
import pe.facturacion.usuario.dominio.UsuarioEmpresa;
import pe.facturacion.usuario.infra.UsuarioEmpresaRepository;
import pe.facturacion.usuario.infra.UsuarioRepository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ADMIN_10;
import static pe.facturacion.Fixtures.SUPER;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;

/**
 * Los repositorios se simulan con listas en memoria para probar las reglas sin base de datos.
 * La interacción real con MySQL la cubre AuthFlowIntegrationTest.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UsuarioServiceTest {

    @Mock UsuarioRepository usuarios;
    @Mock UsuarioEmpresaRepository accesos;
    @Mock ConsultaEmpresas empresas;
    @Mock PasswordEncoder encoder;
    @Mock ContextoUsuario contexto;
    @Mock ApplicationEventPublisher eventos;
    UsuarioService service;

    final List<UsuarioEmpresa> tabla = new ArrayList<>();
    long siguienteId = 100;

    @BeforeEach
    void preparar() {
        service = new UsuarioService(usuarios, accesos, empresas, encoder, contexto, new PoliticaGestionUsuarios(),
                eventos);
        when(encoder.encode(anyString())).thenAnswer(i -> "cifrada:" + i.getArgument(0));
        when(empresas.existe(anyLong())).thenReturn(true);
        when(empresas.resumenes(anyCollection())).thenAnswer(i -> ((Collection<Long>) i.getArgument(0)).stream()
                .collect(Collectors.toMap(id -> id, id -> new EmpresaResumen(id, "2013131295" + (id % 10),
                        "Empresa " + id, null, true))));
        when(usuarios.save(any(Usuario.class))).thenAnswer(i -> conId(i.<Usuario>getArgument(0), siguienteId++));
        when(accesos.save(any(UsuarioEmpresa.class))).thenAnswer(i -> {
            tabla.add(i.getArgument(0));
            return i.getArgument(0);
        });
        when(accesos.findByUsuarioId(anyLong())).thenAnswer(i -> delUsuario(i.getArgument(0)));
        when(accesos.findByUsuarioIdIn(anyCollection())).thenAnswer(i -> tabla.stream()
                .filter(ue -> ((Collection<?>) i.getArgument(0)).contains(ue.getUsuario().getId())).toList());
        when(accesos.findByUsuarioIdAndEmpresaId(anyLong(), anyLong())).thenAnswer(i -> tabla.stream()
                .filter(ue -> ue.getUsuario().getId().equals(i.getArgument(0))
                        && ue.getEmpresaId().equals(i.getArgument(1))).findFirst());
        org.mockito.Mockito.doAnswer(i -> tabla.remove(i.<UsuarioEmpresa>getArgument(0)))
                .when(accesos).delete(any(UsuarioEmpresa.class));
    }

    private List<UsuarioEmpresa> delUsuario(Long id) {
        return tabla.stream().filter(ue -> ue.getUsuario().getId().equals(id)).toList();
    }

    private Usuario existente(long id, Map<Long, Rol> roles) {
        Usuario u = conId(Usuario.crear("Usuario " + id, "u" + id + "@test.pe", "h", false), id);
        roles.forEach((empresa, rol) -> tabla.add(new UsuarioEmpresa(u, empresa, rol)));
        when(usuarios.findById(id)).thenReturn(Optional.of(u));
        return u;
    }

    private static DatosUsuario datos(String email, String clave, Boolean activo, List<AsignacionRol> accesos) {
        return new DatosUsuario("Luis", email, clave, activo, null, accesos, null);
    }

    @Test
    void unAdminCreaUnUsuarioEnSuEmpresa() {
        when(contexto.usuario()).thenReturn(ADMIN_10);
        UsuarioDetalle d = service.crear(datos("Luis@Test.pe", "Inicial123", null,
                List.of(new AsignacionRol(10L, Rol.VENDEDOR))));
        assertThat(d.usuario().getEmail()).isEqualTo("luis@test.pe");
        assertThat(d.usuario().isDebeCambiarClave()).isTrue();
        assertThat(d.usuario().getPasswordHash()).isEqualTo("cifrada:Inicial123");
        assertThat(d.accesos()).extracting(AccesoDetalle::rol).containsExactly(Rol.VENDEDOR);
    }

    @Test
    void reglasDelAlta() {
        when(contexto.usuario()).thenReturn(ADMIN_10);
        List<AsignacionRol> e10 = List.of(new AsignacionRol(10L, Rol.VENDEDOR));
        assertThatThrownBy(() -> service.crear(datos("a@t.pe", "Inicial123", null,
                List.of(new AsignacionRol(11L, Rol.VENDEDOR))))).isInstanceOf(PermisoDenegadoException.class);
        assertThatThrownBy(() -> service.crear(datos("a@t.pe", "corta", null, e10)))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> service.crear(datos("a@t.pe", "Inicial123", null, List.of())))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("al menos una empresa");
        assertThatThrownBy(() -> service.crear(new DatosUsuario("S", "s@t.pe", "Inicial123", null, true, e10, null)))
                .isInstanceOf(PermisoDenegadoException.class);
        when(usuarios.existsByEmailIgnoreCase("a@t.pe")).thenReturn(true);
        assertThatThrownBy(() -> service.crear(datos("a@t.pe", "Inicial123", null, e10)))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void laEmpresaAsignadaDebeExistir() {
        when(contexto.usuario()).thenReturn(SUPER);
        when(empresas.existe(77L)).thenReturn(false);
        assertThatThrownBy(() -> service.crear(datos("a@t.pe", "Inicial123", false,
                List.of(new AsignacionRol(77L, Rol.ADMIN))))).hasMessageContaining("no existe");
    }

    @Test
    void unVendedorNoGestionaUsuarios() {
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        assertThatThrownBy(() -> service.listar(null, Pageable.unpaged())).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void listarSegunQuienConsulta() {
        Usuario u = existente(5L, Map.of(10L, Rol.VENDEDOR, 11L, Rol.CONTADOR));
        when(usuarios.buscar(null, Pageable.unpaged())).thenReturn(new PageImpl<>(List.of(u)));
        when(usuarios.buscarEnEmpresa(10L, "%lu%", Pageable.unpaged())).thenReturn(new PageImpl<>(List.of(u)));

        when(contexto.usuario()).thenReturn(SUPER);
        assertThat(service.listar(" ", Pageable.unpaged()).getContent().get(0).accesos()).hasSize(2);

        when(contexto.usuario()).thenReturn(ADMIN_10);
        // El ADMIN solo ve el acceso a su empresa
        assertThat(service.listar("Lu", Pageable.unpaged()).getContent().get(0).accesos())
                .extracting(AccesoDetalle::empresaId).containsExactly(10L);
    }

    @Test
    void desactivarAOtroCierraSusSesiones() {
        when(contexto.usuario()).thenReturn(SUPER);
        Usuario u = existente(5L, Map.of(10L, Rol.VENDEDOR));
        service.actualizar(5L, datos("u5@test.pe", null, false, List.of(new AsignacionRol(10L, Rol.VENDEDOR))));
        assertThat(u.isActivo()).isFalse();
        verify(eventos).publishEvent(new CredencialesRevocadas(5L));
    }

    @Test
    void restablecerLaClaveDeOtroLeObligaACambiarlaYCierraSesiones() {
        when(contexto.usuario()).thenReturn(ADMIN_10);
        Usuario u = existente(5L, Map.of(10L, Rol.VENDEDOR));
        u.cambiarClave("vieja");
        service.actualizar(5L, datos("u5@test.pe", "Nueva1234", null, List.of(new AsignacionRol(10L, Rol.CONTADOR))));
        assertThat(u.isDebeCambiarClave()).isTrue();
        assertThat(u.getPasswordHash()).isEqualTo("cifrada:Nueva1234");
        assertThat(delUsuario(5L)).extracting(UsuarioEmpresa::getRol).containsExactly(Rol.CONTADOR);
        verify(eventos).publishEvent(new CredencialesRevocadas(5L));
    }

    @Test
    void editarseASiMismoNoCierraSusSesiones() {
        when(contexto.usuario()).thenReturn(ADMIN_10);
        Usuario yo = existente(2L, Map.of(10L, Rol.ADMIN));
        service.actualizar(2L, datos("u2@test.pe", "MiClave999", null, List.of(new AsignacionRol(10L, Rol.ADMIN))));
        assertThat(yo.isDebeCambiarClave()).isFalse();
        verify(eventos, never()).publishEvent(any());
    }

    @Test
    void nadieSeDesactivaNiSeQuitaSuRolDeAdmin() {
        when(contexto.usuario()).thenReturn(ADMIN_10);
        existente(2L, Map.of(10L, Rol.ADMIN));
        assertThatThrownBy(() -> service.actualizar(2L, datos("u2@test.pe", null, false,
                List.of(new AsignacionRol(10L, Rol.ADMIN))))).hasMessageContaining("desactivar tu propio");
        assertThatThrownBy(() -> service.actualizar(2L, datos("u2@test.pe", null, null,
                List.of(new AsignacionRol(10L, Rol.VENDEDOR))))).hasMessageContaining("rol de administrador");
    }

    @Test
    void elSuperadminNoSeQuitaSuPermisoYUnAdminNoLoConcede() {
        Usuario yo = existente(1L, Map.of());
        yo.definirSuperadmin(true);
        when(contexto.usuario()).thenReturn(SUPER);
        assertThatThrownBy(() -> service.actualizar(1L, new DatosUsuario("S", "u1@test.pe", null, null, false,
                List.of(), null))).hasMessageContaining("propio permiso");

        existente(5L, Map.of(10L, Rol.VENDEDOR));
        when(contexto.usuario()).thenReturn(ADMIN_10);
        assertThatThrownBy(() -> service.actualizar(5L, new DatosUsuario("L", "u5@test.pe", null, null, true,
                List.of(new AsignacionRol(10L, Rol.VENDEDOR)), null))).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void unAdminNoVeUsuariosDeOtrasEmpresasNiASuperadmins() {
        when(contexto.usuario()).thenReturn(ADMIN_10);
        existente(6L, Map.of(11L, Rol.VENDEDOR));
        assertThatThrownBy(() -> service.obtener(6L)).isInstanceOf(NoEncontradoException.class);
        Usuario s = existente(7L, Map.of(10L, Rol.ADMIN));
        s.definirSuperadmin(true);
        assertThatThrownBy(() -> service.obtener(7L)).isInstanceOf(PermisoDenegadoException.class);
        when(usuarios.findById(8L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.obtener(8L)).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void quitarleSuUnicaEmpresaNoSePermite() {
        when(contexto.usuario()).thenReturn(ADMIN_10);
        existente(5L, Map.of(10L, Rol.VENDEDOR));
        assertThatThrownBy(() -> service.actualizar(5L, datos("u5@test.pe", null, null, List.of())))
                .hasMessageContaining("al menos una empresa");
    }

    @Test
    void conflictosDeEdicion() {
        when(contexto.usuario()).thenReturn(SUPER);
        existente(5L, Map.of(10L, Rol.VENDEDOR));
        assertThatThrownBy(() -> service.actualizar(5L, new DatosUsuario("L", "u5@test.pe", null, null, null,
                List.of(new AsignacionRol(10L, Rol.VENDEDOR)), 9L))).isInstanceOf(ConflictoException.class);
        when(usuarios.existsByEmailIgnoreCaseAndIdNot("otro@test.pe", 5L)).thenReturn(true);
        assertThatThrownBy(() -> service.actualizar(5L, datos("otro@test.pe", null, null, List.of())))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void elSuperadminReemplazaTodosLosAccesos() {
        when(contexto.usuario()).thenReturn(SUPER);
        existente(5L, Map.of(10L, Rol.VENDEDOR, 11L, Rol.ALMACEN));
        UsuarioDetalle d = service.actualizar(5L, datos("u5@test.pe", null, null,
                List.of(new AsignacionRol(12L, Rol.CONTADOR))));
        assertThat(d.accesos()).extracting(AccesoDetalle::empresaId).containsExactly(12L);
        assertThat(service.obtener(5L).accesos()).hasSize(1);
    }
}
