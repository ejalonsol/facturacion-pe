package pe.facturacion.inventario.aplicacion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.inventario.dominio.Almacen;
import pe.facturacion.inventario.infra.AlmacenRepository;

/** Almacenes de la empresa activa. Todos los ven; los editan ALMACEN y los administradores. */
@Service
public class AlmacenService {

    private final AlmacenRepository almacenes;
    private final ContextoUsuario contexto;

    public AlmacenService(AlmacenRepository almacenes, ContextoUsuario contexto) {
        this.almacenes = almacenes;
        this.contexto = contexto;
    }

    @Transactional(readOnly = true)
    public Page<Almacen> listar(String q, boolean soloActivos, Pageable pageable) {
        contexto.empresaId();
        return almacenes.buscar(Textos.patronBusqueda(q), soloActivos, pageable);
    }

    @Transactional
    public Almacen crear(String codigo, String nombre, String direccion) {
        editar();
        Almacen a = Almacen.crear(codigo, nombre, direccion);
        if (almacenes.existsByCodigo(a.getCodigo())) throw repetido();
        return almacenes.save(a);
    }

    /** @param activo null deja el estado como está */
    @Transactional
    public Almacen actualizar(Long id, Long version, String codigo, String nombre, String direccion, Boolean activo) {
        editar();
        Almacen a = almacenes.findById(id).orElseThrow(() -> new NoEncontradoException("Almacén"));
        a.comprobarVersion(version);
        a.actualizar(codigo, nombre, direccion);
        if (almacenes.existsByCodigoAndIdNot(a.getCodigo(), id)) throw repetido();
        if (Boolean.TRUE.equals(activo)) a.activar();
        if (Boolean.FALSE.equals(activo)) a.desactivar();
        return a;
    }

    private void editar() {
        contexto.empresaId();
        if (!contexto.usuario().puede(Rol.ALMACEN)) {
            throw new PermisoDenegadoException("Solo Almacén o un administrador editan almacenes");
        }
    }

    private static ConflictoException repetido() {
        return new ConflictoException("Ya existe un almacén con ese código");
    }
}
