package pe.facturacion.inventario.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.inventario.dominio.Almacen;
import pe.facturacion.inventario.infra.AlmacenRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ALMACEN_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AlmacenServiceTest {

    @Mock AlmacenRepository repo;
    @Mock ContextoUsuario contexto;
    AlmacenService service;

    @BeforeEach
    void preparar() {
        service = new AlmacenService(repo, contexto);
        when(contexto.usuario()).thenReturn(ALMACEN_10);
        when(repo.save(any())).thenAnswer(i -> conId(i.getArgument(0), 1L));
    }

    @Test
    void codigoValidoYUnico() {
        Almacen a = service.crear(" pri-1 ", " Principal ", " Av. Lima 1 ");
        assertThat(a.getCodigo()).isEqualTo("PRI-1");
        assertThat(a.getNombre()).isEqualTo("Principal");
        assertThat(a.getDireccion()).isEqualTo("Av. Lima 1");
        assertThat(a.isActivo()).isTrue();
        assertThatThrownBy(() -> service.crear("CÓDIGO LARGO", "X", null)).hasMessageContaining("10 letras");
        assertThatThrownBy(() -> service.crear("A1", " ", null)).hasMessageContaining("nombre");
        when(repo.existsByCodigo("PRI-1")).thenReturn(true);
        assertThatThrownBy(() -> service.crear("PRI-1", "Otro", null)).isInstanceOf(ConflictoException.class);

        when(repo.findById(1L)).thenReturn(Optional.of(a));
        assertThat(service.actualizar(1L, 0L, "SEC", "Secundario", null, false).isActivo()).isFalse();
        service.actualizar(1L, null, "SEC", "Secundario", null, true);
        assertThat(a.isActivo()).isTrue();
        when(repo.existsByCodigoAndIdNot("PRI-1", 1L)).thenReturn(true);
        assertThatThrownBy(() -> service.actualizar(1L, null, "PRI-1", "X", null, null)).isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> service.actualizar(2L, null, "X", "X", null, null)).isInstanceOf(NoEncontradoException.class);

        when(repo.buscar(any(), anyBoolean(), any())).thenReturn(Page.empty());
        assertThat(service.listar("pri", true, Pageable.unpaged())).isEmpty();

        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        assertThatThrownBy(() -> service.crear("X", "X", null)).isInstanceOf(PermisoDenegadoException.class);
    }
}
