package pe.facturacion.catalogo.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.catalogo.aplicacion.Vistas.ImagenArchivo;
import pe.facturacion.catalogo.aplicacion.Vistas.ImagenVista;
import pe.facturacion.catalogo.aplicacion.Vistas.ProductoDetalle;
import pe.facturacion.catalogo.dominio.ImagenContenido;
import pe.facturacion.catalogo.dominio.Producto;
import pe.facturacion.catalogo.dominio.ProductoImagen;
import pe.facturacion.catalogo.dominio.ValidadorImagen;
import pe.facturacion.catalogo.infra.ImagenContenidoRepository;
import pe.facturacion.catalogo.infra.ProductoRepository;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;

import java.util.ArrayList;
import java.util.List;

/**
 * Imágenes de un producto: subir (máximo 3), servir, reordenar y borrar.
 * Reordenar se hace en dos pasos dentro de la transacción (primero sin orden, luego el definitivo)
 * para no chocar nunca con el UNIQUE(producto_id, orden) ni con el CHECK de 1 a 3.
 */
@Service
public class ImagenProductoService {

    private final ProductoRepository productos;
    private final ImagenContenidoRepository contenidos;
    private final ContextoUsuario contexto;
    private final PoliticaCatalogo politica;

    public ImagenProductoService(ProductoRepository productos, ImagenContenidoRepository contenidos,
                                 ContextoUsuario contexto, PoliticaCatalogo politica) {
        this.productos = productos;
        this.contenidos = contenidos;
        this.contexto = contexto;
        this.politica = politica;
    }

    @Transactional
    public ImagenVista agregar(Long productoId, String nombreArchivo, byte[] bytes) {
        editar();
        var imagen = ValidadorImagen.validar(nombreArchivo, bytes);
        Producto p = buscar(productoId);
        ProductoImagen nueva = p.agregarImagen(imagen);
        productos.flush(); // inserta la imagen (cascada) y le asigna su id; save() haría un merge con una copia
        contenidos.save(new ImagenContenido(nueva, imagen.contenido()));
        return ImagenVista.de(nueva);
    }

    @Transactional(readOnly = true)
    public ImagenArchivo contenido(Long productoId, Long imagenId) {
        contexto.empresaId();
        ProductoImagen imagen = buscar(productoId).imagen(imagenId); // comprueba que es de este producto
        byte[] bytes = contenidos.findById(imagen.getId())
                .orElseThrow(() -> new NoEncontradoException("Imagen")).getContenido();
        return new ImagenArchivo(imagen.getTipoMime(), imagen.getSha256(), bytes);
    }

    /** @param idsEnOrden todas las imágenes del producto; la primera pasa a ser la principal */
    @Transactional
    public ProductoDetalle reordenar(Long productoId, List<Long> idsEnOrden) {
        editar();
        Producto p = buscar(productoId);
        p.liberarOrden();
        productos.flush();
        p.ordenarImagenes(idsEnOrden);
        productos.flush();
        return ProductoDetalle.de(p);
    }

    @Transactional
    public ProductoDetalle eliminar(Long productoId, Long imagenId) {
        editar();
        Producto p = buscar(productoId);
        List<Long> restantes = new ArrayList<>(p.idsDeImagenes());
        p.quitarImagen(imagenId);
        restantes.remove(imagenId);
        productos.flush();
        p.ordenarImagenes(restantes);
        productos.flush();
        return ProductoDetalle.de(p);
    }

    private void editar() {
        contexto.empresaId();
        politica.comprobarEdicion(contexto.usuario());
    }

    private Producto buscar(Long id) {
        return productos.findById(id).orElseThrow(() -> new NoEncontradoException("Producto"));
    }
}
