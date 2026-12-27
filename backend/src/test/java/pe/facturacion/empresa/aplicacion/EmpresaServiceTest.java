package pe.facturacion.empresa.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import pe.facturacion.common.dominio.Ruc;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.dominio.DatosEmpresa;
import pe.facturacion.empresa.dominio.Empresa;
import pe.facturacion.empresa.infra.EmpresaRepository;
import pe.facturacion.empresa.infra.LogoEmpresaRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ADMIN_10;
import static pe.facturacion.Fixtures.SUPER;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;

@ExtendWith(MockitoExtension.class)
class EmpresaServiceTest {

    private static final String RUC = "20131312955";
    private static final String OTRO_RUC = "20100070970";

    @Mock EmpresaRepository repo;
    @Mock LogoEmpresaRepository logos;
    @Mock ContextoUsuario contexto;
    EmpresaService service;

    @BeforeEach
    void preparar() {
        service = new EmpresaService(repo, contexto, new PoliticaEmpresa());
    }

    private static DatosEmpresa datos(String razon) {
        return new DatosEmpresa(razon, null, null, null, null, null, null, null, null);
    }

    private Empresa empresa10() {
        Empresa e = conId(Empresa.registrar(Ruc.de(RUC), datos("Andina SAC")), 10L);
        when(repo.findById(10L)).thenReturn(Optional.of(e));
        return e;
    }

    @Test
    void elSuperadminListaYCrea() {
        when(contexto.usuario()).thenReturn(SUPER);
        when(repo.buscar("%and%", Pageable.unpaged())).thenReturn(Page.empty());
        assertThat(service.listar("And", Pageable.unpaged())).isEmpty();

        when(repo.save(any(Empresa.class))).thenAnswer(i -> i.getArgument(0));
        Empresa e = service.crear(RUC, datos("Andina SAC"));
        assertThat(e.getRuc().numero()).isEqualTo(RUC);
    }

    @Test
    void noCreaUnRucRepetido() {
        when(contexto.usuario()).thenReturn(SUPER);
        when(repo.existsByRucNumero(RUC)).thenReturn(true);
        assertThatThrownBy(() -> service.crear(RUC, datos("A"))).isInstanceOf(ConflictoException.class);
        verify(repo, never()).save(any());
    }

    @Test
    void unAdminNoListaNiCreaEmpresas() {
        when(contexto.usuario()).thenReturn(ADMIN_10);
        assertThatThrownBy(() -> service.listar(null, Pageable.unpaged())).isInstanceOf(PermisoDenegadoException.class);
        assertThatThrownBy(() -> service.crear(RUC, datos("A"))).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void unAdminEditaLosDatosDeSuEmpresa() {
        when(contexto.usuario()).thenReturn(ADMIN_10);
        Empresa e = empresa10();
        service.actualizar(10L, 0L, RUC, datos("Andina Nueva SAC"), null);
        assertThat(e.getRazonSocial()).isEqualTo("Andina Nueva SAC");
        assertThat(service.obtener(10L)).isSameAs(e);
    }

    @Test
    void unAdminNoCambiaElRucNiElEstadoNiTocaOtraEmpresa() {
        when(contexto.usuario()).thenReturn(ADMIN_10);
        empresa10();
        assertThatThrownBy(() -> service.actualizar(10L, null, OTRO_RUC, datos("A"), null))
                .isInstanceOf(PermisoDenegadoException.class).hasMessageContaining("RUC");
        assertThatThrownBy(() -> service.actualizar(10L, null, RUC, datos("A"), false))
                .isInstanceOf(PermisoDenegadoException.class).hasMessageContaining("activar");
        assertThatThrownBy(() -> service.obtener(11L)).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void unVendedorNoAdministraLaEmpresa() {
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        assertThatThrownBy(() -> service.obtener(10L)).isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void rechazaUnaVersionDesactualizada() {
        when(contexto.usuario()).thenReturn(ADMIN_10);
        empresa10();
        assertThatThrownBy(() -> service.actualizar(10L, 7L, RUC, datos("A"), null))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void elSuperadminCambiaElRucYDesactiva() {
        when(contexto.usuario()).thenReturn(SUPER);
        Empresa e = empresa10();
        service.actualizar(10L, null, OTRO_RUC, datos("A"), false);
        assertThat(e.getRuc().numero()).isEqualTo(OTRO_RUC);
        assertThat(e.isActivo()).isFalse();
        service.actualizar(10L, null, OTRO_RUC, datos("A"), true);
        assertThat(e.isActivo()).isTrue();
    }

    @Test
    void elSuperadminNoPoneUnRucDeOtraEmpresa() {
        when(contexto.usuario()).thenReturn(SUPER);
        empresa10();
        when(repo.existsByRucNumeroAndIdNot(OTRO_RUC, 10L)).thenReturn(true);
        assertThatThrownBy(() -> service.actualizar(10L, null, OTRO_RUC, datos("A"), null))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void empresaInexistente() {
        when(contexto.usuario()).thenReturn(SUPER);
        when(repo.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.obtener(99L)).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void consultasParaOtrosModulos() {
        ConsultaEmpresas consultas = new ConsultaEmpresas(repo, logos);
        Empresa activa = conId(Empresa.registrar(Ruc.de(RUC), datos("Andina")), 10L);
        Empresa inactiva = conId(Empresa.registrar(Ruc.de(OTRO_RUC), datos("Bodega")), 11L);
        inactiva.desactivar();
        when(repo.findAllById(Set.of(10L, 11L))).thenReturn(List.of(activa, inactiva));
        when(repo.findByActivoTrueOrderByRazonSocial()).thenReturn(List.of(activa));
        when(repo.findById(11L)).thenReturn(Optional.of(inactiva));
        when(repo.existsById(10L)).thenReturn(true);

        Map<Long, EmpresaResumen> r = consultas.resumenes(Set.of(10L, 11L));
        assertThat(r.get(10L).activa()).isTrue();
        assertThat(r.get(11L).ruc()).isEqualTo(OTRO_RUC);
        assertThat(consultas.resumenes(Set.of())).isEmpty();
        assertThat(consultas.activas()).extracting(EmpresaResumen::id).containsExactly(10L);
        assertThat(consultas.estaActiva(11L)).isFalse();
        assertThat(consultas.existe(10L)).isTrue();

        // Para ventas: datos del emisor y logo del PDF
        when(repo.findById(10L)).thenReturn(Optional.of(activa));
        assertThat(consultas.emisor(10L).ruc()).isEqualTo(RUC);
        assertThat(consultas.emisor(10L).diasEmisionAtrasada()).isEqualTo(DatosEmpresa.DIAS_EMISION_POR_DEFECTO);
        when(repo.findById(12L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> consultas.emisor(12L)).isInstanceOf(NoEncontradoException.class);
        when(logos.findById(10L)).thenReturn(Optional.empty());
        assertThat(consultas.logo(10L)).isEmpty();
        when(logos.existsById(10L)).thenReturn(false);
        assertThat(consultas.tieneLogo(10L)).isFalse();
    }
}
