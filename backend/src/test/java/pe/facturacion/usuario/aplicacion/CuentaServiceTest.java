package pe.facturacion.usuario.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;
import pe.facturacion.common.config.AppProperties;
import pe.facturacion.common.error.NoAutenticadoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.aplicacion.EmpresaResumen;
import pe.facturacion.usuario.dominio.Usuario;
import pe.facturacion.usuario.dominio.UsuarioEmpresa;
import pe.facturacion.usuario.infra.UsuarioEmpresaRepository;
import pe.facturacion.usuario.infra.UsuarioRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.conId;

@ExtendWith(MockitoExtension.class)
class CuentaServiceTest {

    static final Clock RELOJ = Clock.fixed(Instant.parse("2026-01-15T14:00:00Z"), ZoneOffset.UTC);

    @Mock UsuarioRepository usuarios;
    @Mock UsuarioEmpresaRepository accesos;
    @Mock ConsultaEmpresas empresas;
    @Mock PasswordEncoder encoder;
    CuentaService cuentas;
    Usuario ana;

    @BeforeEach
    void preparar() {
        cuentas = new CuentaService(usuarios, accesos, empresas, encoder, RELOJ);
        ana = conId(Usuario.crear("Ana", "ana@test.pe", "h-actual", false), 5L);
    }

    private static EmpresaResumen empresa(long id, String razon, boolean activa) {
        return new EmpresaResumen(id, "20131312955", razon, null, activa);
    }

    @Test
    void verificaCredenciales() {
        when(usuarios.findByEmailIgnoreCase("ana@test.pe")).thenReturn(Optional.of(ana));
        when(encoder.matches("buena", "h-actual")).thenReturn(true);
        when(encoder.matches("mala", "h-actual")).thenReturn(false);
        assertThat(cuentas.verificarCredenciales(" ana@test.pe ", "buena")).contains(ana);
        assertThat(cuentas.verificarCredenciales("ana@test.pe", "mala")).isEmpty();
        assertThat(cuentas.verificarCredenciales(null, "x")).isEmpty();
    }

    @Test
    void soloDevuelveUsuariosActivosYRegistraElAcceso() {
        when(usuarios.findById(5L)).thenReturn(Optional.of(ana));
        assertThat(cuentas.activo(5L)).contains(ana);
        cuentas.registrarAcceso(5L);
        assertThat(ana.getUltimoAcceso()).isEqualTo(LocalDateTime.of(2026, 1, 15, 14, 0));
        ana.desactivar();
        assertThat(cuentas.activo(5L)).isEmpty();
    }

    @Test
    void rolSoloEnEmpresasActivas() {
        when(accesos.findByUsuarioIdAndEmpresaId(5L, 10L)).thenReturn(Optional.of(new UsuarioEmpresa(ana, 10L, Rol.VENDEDOR)));
        when(empresas.estaActiva(10L)).thenReturn(true, false);
        assertThat(cuentas.rolEn(5L, 10L)).contains(Rol.VENDEDOR);
        assertThat(cuentas.rolEn(5L, 10L)).isEmpty();
    }

    @Test
    void empresasDisponiblesOrdenadasYSoloActivas() {
        when(accesos.findByUsuarioId(5L)).thenReturn(List.of(
                new UsuarioEmpresa(ana, 10L, Rol.VENDEDOR), new UsuarioEmpresa(ana, 11L, Rol.ADMIN),
                new UsuarioEmpresa(ana, 12L, Rol.CONTADOR)));
        when(empresas.resumenes(List.of(10L, 11L, 12L))).thenReturn(Map.of(
                10L, empresa(10, "Zeta SAC", true), 11L, empresa(11, "Alfa SAC", true),
                12L, empresa(12, "Cerrada SAC", false)));
        assertThat(cuentas.empresasDisponibles(ana)).extracting(AccesoDetalle::razonSocial)
                .containsExactly("Alfa SAC", "Zeta SAC");
    }

    @Test
    void elSuperadminEntraATodasComoAdmin() {
        ana.definirSuperadmin(true);
        when(empresas.activas()).thenReturn(List.of(empresa(10, "Alfa", true)));
        assertThat(cuentas.empresasDisponibles(ana)).extracting(AccesoDetalle::rol).containsExactly(Rol.ADMIN);
    }

    @Test
    void cambiarLaClavePropia() {
        when(usuarios.findById(5L)).thenReturn(Optional.of(ana));
        when(encoder.matches("mal", "h-actual")).thenReturn(false);
        assertThatThrownBy(() -> cuentas.cambiarClave(5L, "mal", "Nueva1234"))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("actual no es correcta");

        when(encoder.matches("bien", "h-actual")).thenReturn(true);
        when(encoder.matches("bien1234", "h-actual")).thenReturn(true);
        assertThatThrownBy(() -> cuentas.cambiarClave(5L, "bien", "bien1234")).hasMessageContaining("distinta");

        when(encoder.matches("Nueva1234", "h-actual")).thenReturn(false);
        when(encoder.encode("Nueva1234")).thenReturn("h-nueva");
        cuentas.cambiarClave(5L, "bien", "Nueva1234");
        assertThat(ana.getPasswordHash()).isEqualTo("h-nueva");
        assertThat(ana.isDebeCambiarClave()).isFalse();

        when(usuarios.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> cuentas.cambiarClave(9L, "a", "b")).isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void elInicializadorCreaElSuperadminSoloSiNoHayUsuarios() {
        AppProperties.Bootstrap b = new AppProperties.Bootstrap("", "Admin@Local.pe", "Inicial123");
        AppProperties props = new AppProperties(null, null, b);
        InicializadorAdmin init = new InicializadorAdmin(usuarios, encoder, props);
        ApplicationArguments args = mock(ApplicationArguments.class);

        when(usuarios.count()).thenReturn(3L);
        init.run(args);
        verify(usuarios, never()).save(any());

        when(usuarios.count()).thenReturn(0L);
        when(encoder.encode("Inicial123")).thenReturn("h");
        when(usuarios.save(any(Usuario.class))).thenAnswer(i -> {
            Usuario u = i.getArgument(0);
            assertThat(u.isSuperadmin()).isTrue();
            assertThat(u.isDebeCambiarClave()).isTrue();
            assertThat(u.getEmail()).isEqualTo("admin@local.pe");
            assertThat(u.getNombre()).isEqualTo("Administrador");
            return u;
        });
        init.run(args);
        verify(usuarios).save(any(Usuario.class));

        // Sin contraseña configurada no crea nada
        new InicializadorAdmin(usuarios, encoder, new AppProperties(null, null,
                new AppProperties.Bootstrap("A", "a@a.pe", ""))).run(args);
        verify(usuarios).save(any(Usuario.class));
    }
}
