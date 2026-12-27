package pe.facturacion.catalogo.aplicacion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.catalogo.aplicacion.Vistas.ProductoDetalle;
import pe.facturacion.catalogo.aplicacion.Vistas.ProductoFila;
import pe.facturacion.catalogo.dominio.Categoria;
import pe.facturacion.catalogo.dominio.DatosProducto;
import pe.facturacion.catalogo.dominio.Producto;
import pe.facturacion.catalogo.infra.CategoriaRepository;
import pe.facturacion.catalogo.infra.ProductoImagenRepository;
import pe.facturacion.catalogo.infra.ProductoRepository;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;

import java.util.Map;
import java.util.stream.Collectors;

/** Casos de uso de productos de la empresa activa (sin imágenes, ver {@link ImagenProductoService}). */
@Service
public class ProductoService {

    private final ProductoRepository productos;
    private final ProductoImagenRepository imagenes;
    private final CategoriaRepository categorias;
    private final ContextoUsuario contexto;
    private final PoliticaCatalogo politica;

    public ProductoService(ProductoRepository productos, ProductoImagenRepository imagenes,
                           CategoriaRepository categorias, ContextoUsuario contexto, PoliticaCatalogo politica) {
        this.productos = productos;
        this.imagenes = imagenes;
        this.categorias = categorias;
        this.contexto = contexto;
        this.politica = politica;
    }

    @Transactional(readOnly = true)
    public Page<ProductoFila> listar(String q, Long categoriaId, boolean soloActivos, Pageable pageable) {
        contexto.empresaId();
        Page<Producto> pagina = productos.buscar(Textos.patronBusqueda(q), categoriaId, soloActivos, pageable);
        Map<Long, Long> principal = pagina.isEmpty() ? Map.of()
                : imagenes.principales(pagina.map(Producto::getId).getContent()).stream()
                    .collect(Collectors.toMap(ProductoImagenRepository.Principal::getProductoId,
                            ProductoImagenRepository.Principal::getImagenId));
        return pagina.map(p -> ProductoFila.de(p, principal.get(p.getId())));
    }

    @Transactional(readOnly = true)
    public ProductoDetalle obtener(Long id) {
        contexto.empresaId();
        return ProductoDetalle.de(buscar(id));
    }

    @Transactional
    public ProductoDetalle crear(DatosProducto datos, Long categoriaId) {
        editar();
        if (productos.existsByCodigo(datos.codigo())) throw codigoRepetido();
        Producto p = productos.save(Producto.crear(datos, categoria(categoriaId)));
        return ProductoDetalle.de(p);
    }

    /** @param activo null deja el estado como está */
    @Transactional
    public ProductoDetalle actualizar(Long id, Long version, DatosProducto datos, Long categoriaId, Boolean activo) {
        editar();
        Producto p = buscar(id);
        p.comprobarVersion(version);
        if (productos.existsByCodigoAndIdNot(datos.codigo(), id)) throw codigoRepetido();
        p.actualizar(datos, categoria(categoriaId));
        if (Boolean.TRUE.equals(activo)) p.activar();
        if (Boolean.FALSE.equals(activo)) p.desactivar();
        return ProductoDetalle.de(p);
    }

    private void editar() {
        contexto.empresaId();
        politica.comprobarEdicion(contexto.usuario());
    }

    private Categoria categoria(Long id) {
        return id == null ? null : categorias.findById(id).orElseThrow(() -> new NoEncontradoException("Categoría"));
    }

    private Producto buscar(Long id) {
        return productos.findById(id).orElseThrow(() -> new NoEncontradoException("Producto"));
    }

    private static ConflictoException codigoRepetido() {
        return new ConflictoException("Ya existe un producto con ese código");
    }
}
