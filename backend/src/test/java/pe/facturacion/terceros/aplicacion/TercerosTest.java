package pe.facturacion.terceros.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import pe.facturacion.common.dominio.DocumentoIdentidad;
import pe.facturacion.common.dominio.TipoDocumento;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.terceros.dominio.Cliente;
import pe.facturacion.terceros.dominio.DatosTercero;
import pe.facturacion.terceros.dominio.Proveedor;
import pe.facturacion.terceros.infra.ClienteRepository;
import pe.facturacion.terceros.infra.ProveedorRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ALMACEN_10;
import static pe.facturacion.Fixtures.CONTADOR_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TercerosTest {

    static final DocumentoIdentidad RUC = DocumentoIdentidad.de(TipoDocumento.RUC, "20131312955");
    static final DocumentoIdentidad DNI = DocumentoIdentidad.de(TipoDocumento.DNI, "12345678");

    @Mock ClienteRepository clientesRepo;
    @Mock ProveedorRepository proveedoresRepo;
    @Mock ContextoUsuario contexto;
    ClienteService clientes;
    ProveedorService proveedores;

    @BeforeEach
    void preparar() {
        clientes = new ClienteService(clientesRepo, contexto, new PoliticaTerceros());
        proveedores = new ProveedorService(proveedoresRepo, contexto, new PoliticaTerceros());
        when(clientesRepo.save(any())).thenAnswer(i -> conId(i.getArgument(0), 1L));
        when(proveedoresRepo.save(any())).thenAnswer(i -> conId(i.getArgument(0), 1L));
    }

    @Test
    void normalizaLosDatosDeContacto() {
        DatosTercero d = new DatosTercero(" Andina SAC ", " ", " Ventas@Andina.PE ", "");
        assertThat(d.nombre()).isEqualTo("Andina SAC");
        assertThat(d.direccion()).isNull();
        assertThat(d.email()).isEqualTo("ventas@andina.pe");
        assertThat(d.telefono()).isNull();
        assertThatThrownBy(() -> new DatosTercero(" ", null, null, null)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> new DatosTercero("x".repeat(201), null, null, null)).hasMessageContaining("200");
        assertThatThrownBy(() -> new DatosTercero("A", null, "no-es-email", null)).hasMessageContaining("email");
    }

    @Test
    void clientesLosEditanVentasYContabilidad() {
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        Cliente c = clientes.crear(RUC, new DatosTercero("Andina SAC", "Av. Lima 1", null, "999"));
        assertThat(c.getDocumento()).isEqualTo(RUC);
        assertThat(c.getDireccion()).isEqualTo("Av. Lima 1");
        assertThat(c.getTelefono()).isEqualTo("999");
        assertThat(c.getEmail()).isNull();

        when(clientesRepo.existsByDocumentoTipoAndDocumentoNumero(TipoDocumento.RUC, "20131312955")).thenReturn(true);
        assertThatThrownBy(() -> clientes.crear(RUC, new DatosTercero("Otra", null, null, null))).isInstanceOf(ConflictoException.class);

        when(clientesRepo.findById(1L)).thenReturn(Optional.of(c));
        when(contexto.usuario()).thenReturn(CONTADOR_10);
        Cliente editado = clientes.actualizar(1L, 0L, DNI, new DatosTercero("Ana Pérez", null, "ana@x.pe", null), false);
        assertThat(editado.getDocumento()).isEqualTo(DNI);
        assertThat(editado.getNombre()).isEqualTo("Ana Pérez");
        assertThat(editado.isActivo()).isFalse();
        clientes.actualizar(1L, null, DNI, new DatosTercero("Ana Pérez", null, null, null), true);
        assertThat(c.isActivo()).isTrue();
        when(clientesRepo.existsByDocumentoTipoAndDocumentoNumeroAndIdNot(TipoDocumento.RUC, "20131312955", 1L)).thenReturn(true);
        assertThatThrownBy(() -> clientes.actualizar(1L, null, RUC, new DatosTercero("A", null, null, null), null))
                .isInstanceOf(ConflictoException.class);
        assertThat(clientes.obtener(1L)).isSameAs(c);
        assertThatThrownBy(() -> clientes.obtener(2L)).isInstanceOf(NoEncontradoException.class);

        when(clientesRepo.buscar(any(), anyBoolean(), any())).thenReturn(Page.empty());
        assertThat(clientes.listar("ana", false, Pageable.unpaged())).isEmpty();

        when(contexto.usuario()).thenReturn(ALMACEN_10);
        assertThatThrownBy(() -> clientes.crear(DNI, new DatosTercero("A", null, null, null)))
                .isInstanceOf(PermisoDenegadoException.class);
    }

    @Test
    void proveedoresLosEditanAlmacenYContabilidad() {
        when(contexto.usuario()).thenReturn(ALMACEN_10);
        Proveedor p = proveedores.crear(RUC, new DatosTercero("Distribuidora SAC", null, null, null));
        assertThat(p.getNombre()).isEqualTo("Distribuidora SAC");
        when(proveedoresRepo.existsByDocumentoTipoAndDocumentoNumero(TipoDocumento.RUC, "20131312955")).thenReturn(true);
        assertThatThrownBy(() -> proveedores.crear(RUC, new DatosTercero("X", null, null, null))).isInstanceOf(ConflictoException.class);

        when(proveedoresRepo.findById(1L)).thenReturn(Optional.of(p));
        assertThat(proveedores.actualizar(1L, 0L, DNI, new DatosTercero("Juan", null, null, null), false).isActivo()).isFalse();
        proveedores.actualizar(1L, null, DNI, new DatosTercero("Juan", null, null, null), true);
        assertThat(p.isActivo()).isTrue();
        when(proveedoresRepo.existsByDocumentoTipoAndDocumentoNumeroAndIdNot(TipoDocumento.RUC, "20131312955", 1L)).thenReturn(true);
        assertThatThrownBy(() -> proveedores.actualizar(1L, null, RUC, new DatosTercero("A", null, null, null), null))
                .isInstanceOf(ConflictoException.class);
        assertThat(proveedores.obtener(1L)).isSameAs(p);
        assertThatThrownBy(() -> proveedores.obtener(9L)).isInstanceOf(NoEncontradoException.class);
        when(proveedoresRepo.buscar(any(), anyBoolean(), any())).thenReturn(Page.empty());
        assertThat(proveedores.listar(null, true, Pageable.unpaged())).isEmpty();

        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        assertThatThrownBy(() -> proveedores.crear(DNI, new DatosTercero("A", null, null, null)))
                .isInstanceOf(PermisoDenegadoException.class);
    }
}
