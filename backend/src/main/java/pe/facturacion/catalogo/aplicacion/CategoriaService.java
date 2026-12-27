package pe.facturacion.catalogo.aplicacion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.catalogo.dominio.Categoria;
import pe.facturacion.catalogo.infra.CategoriaRepository;
import pe.facturacion.catalogo.infra.ProductoRepository;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;

/** Casos de uso de categorías de la empresa activa. */
@Service
public class CategoriaService {

    private final CategoriaRepository categorias;
    private final ProductoRepository productos;
    private final ContextoUsuario contexto;
    private final PoliticaCatalogo politica;

    public CategoriaService(CategoriaRepository categorias, ProductoRepository productos, ContextoUsuario contexto,
                            PoliticaCatalogo politica) {
        this.categorias = categorias;
        this.productos = productos;
        this.contexto = contexto;
        this.politica = politica;
    }

    @Transactional(readOnly = true)
    public Page<Categoria> listar(String q, boolean soloActivas, Pageable pageable) {
        contexto.empresaId();
        return categorias.buscar(Textos.patronBusqueda(q), soloActivas, pageable);
    }

    @Transactional(readOnly = true)
    public Categoria obtener(Long id) {
        contexto.empresaId();
        return buscar(id);
    }

    @Transactional
    public Categoria crear(String nombre, String descripcion) {
        editar();
        Categoria c = Categoria.crear(nombre, descripcion);
        if (categorias.existsByNombre(c.getNombre())) throw nombreRepetido();
        return categorias.save(c);
    }

    /** @param activo null deja el estado como está */
    @Transactional
    public Categoria actualizar(Long id, Long version, String nombre, String descripcion, Boolean activo) {
        editar();
        Categoria c = buscar(id);
        c.comprobarVersion(version);
        c.actualizar(nombre, descripcion);
        if (categorias.existsByNombreAndIdNot(c.getNombre(), id)) throw nombreRepetido();
        if (Boolean.TRUE.equals(activo)) c.activar();
        if (Boolean.FALSE.equals(activo)) c.desactivar();
        return c;
    }

    /** Solo si no tiene productos; si los tiene, se desactiva. */
    @Transactional
    public void eliminar(Long id) {
        editar();
        Categoria c = buscar(id);
        if (productos.existsByCategoriaId(id)) {
            throw new ConflictoException("La categoría tiene productos: desactívala en lugar de eliminarla");
        }
        categorias.delete(c);
    }

    private void editar() {
        contexto.empresaId();
        politica.comprobarEdicion(contexto.usuario());
    }

    private Categoria buscar(Long id) {
        return categorias.findById(id).orElseThrow(() -> new NoEncontradoException("Categoría"));
    }

    private static ConflictoException nombreRepetido() {
        return new ConflictoException("Ya existe una categoría con ese nombre");
    }
}
