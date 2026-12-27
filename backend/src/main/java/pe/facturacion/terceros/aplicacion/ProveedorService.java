package pe.facturacion.terceros.aplicacion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.dominio.DocumentoIdentidad;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.terceros.dominio.Proveedor;
import pe.facturacion.terceros.dominio.DatosTercero;
import pe.facturacion.terceros.infra.ProveedorRepository;

/** Casos de uso de proveedores de la empresa activa. */
@Service
public class ProveedorService {

    private final ProveedorRepository repositorio;
    private final ContextoUsuario contexto;
    private final PoliticaTerceros politica;

    public ProveedorService(ProveedorRepository repositorio, ContextoUsuario contexto, PoliticaTerceros politica) {
        this.repositorio = repositorio;
        this.contexto = contexto;
        this.politica = politica;
    }

    @Transactional(readOnly = true)
    public Page<Proveedor> listar(String q, boolean soloActivos, Pageable pageable) {
        contexto.empresaId();
        return repositorio.buscar(Textos.patronBusqueda(q), soloActivos, pageable);
    }

    @Transactional(readOnly = true)
    public Proveedor obtener(Long id) {
        contexto.empresaId();
        return buscar(id);
    }

    @Transactional
    public Proveedor crear(DocumentoIdentidad documento, DatosTercero datos) {
        editar();
        if (repositorio.existsByDocumentoTipoAndDocumentoNumero(documento.tipo(), documento.numero())) throw repetido();
        return repositorio.save(Proveedor.registrar(documento, datos));
    }

    /** @param activo null deja el estado como está */
    @Transactional
    public Proveedor actualizar(Long id, Long version, DocumentoIdentidad documento, DatosTercero datos, Boolean activo) {
        editar();
        Proveedor t = buscar(id);
        t.comprobarVersion(version);
        if (repositorio.existsByDocumentoTipoAndDocumentoNumeroAndIdNot(documento.tipo(), documento.numero(), id)) {
            throw repetido();
        }
        t.cambiarDocumento(documento);
        t.actualizar(datos);
        if (Boolean.TRUE.equals(activo)) t.activar();
        if (Boolean.FALSE.equals(activo)) t.desactivar();
        return t;
    }

    private void editar() {
        contexto.empresaId();
        politica.comprobarEdicionProveedores(contexto.usuario());
    }

    private Proveedor buscar(Long id) {
        return repositorio.findById(id).orElseThrow(() -> new NoEncontradoException("Proveedor"));
    }

    private static ConflictoException repetido() {
        return new ConflictoException("Ya existe un proveedor con ese documento");
    }
}
