package pe.facturacion.auth.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.facturacion.auth.aplicacion.ResolutorAcceso.Anonimo;
import pe.facturacion.auth.aplicacion.ResolutorAcceso.Autenticado;
import pe.facturacion.auth.aplicacion.ResolutorAcceso.SinAccesoAEmpresa;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.usuario.aplicacion.CuentaService;
import pe.facturacion.usuario.dominio.Usuario;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.conId;

@ExtendWith(MockitoExtension.class)
class ResolutorAccesoTest {

    @Mock JwtService jwt;
    @Mock CuentaService cuentas;
    @Mock ConsultaEmpresas empresas;
    ResolutorAcceso resolutor;
    Usuario ana;

    @BeforeEach
    void preparar() {
        resolutor = new ResolutorAcceso(jwt, cuentas, empresas);
        ana = conId(Usuario.crear("Ana", "ana@test.pe", "h", false), 5L);
    }

    private void tokenValido() {
        when(jwt.validar("t")).thenReturn(Optional.of(5L));
        when(cuentas.activo(5L)).thenReturn(Optional.of(ana));
    }

    @Test
    void tokenInvalidoOUsuarioInactivoEsAnonimo() {
        when(jwt.validar("malo")).thenReturn(Optional.empty());
        assertThat(resolutor.resolver("malo", null)).isInstanceOf(Anonimo.class);
        when(jwt.validar("t")).thenReturn(Optional.of(5L));
        when(cuentas.activo(5L)).thenReturn(Optional.empty());
        assertThat(resolutor.resolver("t", null)).isInstanceOf(Anonimo.class);
    }

    @Test
    void sinEmpresaNoHayRol() {
        tokenValido();
        Autenticado a = (Autenticado) resolutor.resolver("t", null);
        assertThat(a.usuario().id()).isEqualTo(5L);
        assertThat(a.usuario().rol()).isNull();
    }

    @Test
    void conAccesoTomaSuRol() {
        tokenValido();
        when(cuentas.rolEn(5L, 10L)).thenReturn(Optional.of(Rol.ALMACEN));
        Autenticado a = (Autenticado) resolutor.resolver("t", 10L);
        assertThat(a.usuario().rol()).isEqualTo(Rol.ALMACEN);
        assertThat(a.usuario().empresaId()).isEqualTo(10L);
    }

    @Test
    void sinAccesoSeRechaza() {
        tokenValido();
        when(cuentas.rolEn(5L, 11L)).thenReturn(Optional.empty());
        assertThat(resolutor.resolver("t", 11L)).isInstanceOf(SinAccesoAEmpresa.class);
    }

    @Test
    void elSuperadminEntraComoAdminACualquierEmpresaQueExista() {
        tokenValido();
        ana.definirSuperadmin(true);
        when(cuentas.rolEn(5L, 11L)).thenReturn(Optional.empty());
        when(empresas.existe(11L)).thenReturn(true);
        when(empresas.existe(99L)).thenReturn(false);
        when(cuentas.rolEn(5L, 99L)).thenReturn(Optional.empty());
        assertThat(((Autenticado) resolutor.resolver("t", 11L)).usuario().rol()).isEqualTo(Rol.ADMIN);
        assertThat(resolutor.resolver("t", 99L)).isInstanceOf(SinAccesoAEmpresa.class);
    }
}
