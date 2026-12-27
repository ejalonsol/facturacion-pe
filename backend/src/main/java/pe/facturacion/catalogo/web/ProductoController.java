package pe.facturacion.catalogo.web;

import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.facturacion.catalogo.aplicacion.ImagenProductoService;
import pe.facturacion.catalogo.aplicacion.ImportacionProductos;
import pe.facturacion.catalogo.aplicacion.ProductoService;
import pe.facturacion.catalogo.aplicacion.Vistas.ImagenVista;
import pe.facturacion.catalogo.aplicacion.Vistas.ProductoDetalle;
import pe.facturacion.catalogo.aplicacion.Vistas.ProductoFila;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.catalogo.dominio.CodigoDetraccion;
import pe.facturacion.catalogo.dominio.UnidadMedida;
import pe.facturacion.catalogo.web.CatalogoDtos.CatalogosProductoDto;
import pe.facturacion.catalogo.web.CatalogoDtos.OrdenImagenesRequest;
import pe.facturacion.catalogo.web.CatalogoDtos.ProductoRequest;
import pe.facturacion.common.web.PageResponse;

import java.io.IOException;

/** Productos, sus imágenes y la importación CSV. Solo traduce HTTP. */
@RestController
@RequestMapping("/api/productos")
public class ProductoController {

    private final ProductoService productos;
    private final ImagenProductoService imagenes;
    private final ImportacionProductos importacion;

    public ProductoController(ProductoService productos, ImagenProductoService imagenes,
                              ImportacionProductos importacion) {
        this.productos = productos;
        this.imagenes = imagenes;
        this.importacion = importacion;
    }

    @GetMapping
    public PageResponse<ProductoFila> listar(@RequestParam(required = false) String q,
                                             @RequestParam(required = false) Long categoriaId,
                                             @RequestParam(defaultValue = "false") boolean soloActivos,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        var pagina = productos.listar(q, categoriaId, soloActivos, PageResponse.pedido(page, size, Sort.by("codigo")));
        return PageResponse.of(pagina, f -> f);
    }

    @GetMapping("/catalogos")
    public CatalogosProductoDto catalogos() {
        return new CatalogosProductoDto(CatalogoDtos.opciones(UnidadMedida.class),
                CatalogoDtos.opciones(AfectacionIgv.class), CatalogoDtos.opciones(CodigoDetraccion.class),
                ImportacionProductos.COLUMNAS);
    }

    @GetMapping("/{id}")
    public ProductoDetalle obtener(@PathVariable Long id) {
        return productos.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductoDetalle crear(@Valid @RequestBody ProductoRequest req) {
        return productos.crear(req.datos(), req.categoriaId());
    }

    @PutMapping("/{id}")
    public ProductoDetalle actualizar(@PathVariable Long id, @Valid @RequestBody ProductoRequest req) {
        return productos.actualizar(id, req.version(), req.datos(), req.categoriaId(), req.activo());
    }

    // --- Imágenes -----------------------------------------------------------------

    @PostMapping(path = "/{id}/imagenes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImagenVista subirImagen(@PathVariable Long id, @RequestPart("archivo") MultipartFile archivo)
            throws IOException {
        return imagenes.agregar(id, archivo.getOriginalFilename(), archivo.getBytes());
    }

    /** Se sirve aparte, nunca dentro del JSON. El ETag (SHA-256) permite al navegador reutilizar su copia. */
    @GetMapping("/{id}/imagenes/{imagenId}")
    public ResponseEntity<byte[]> imagen(@PathVariable Long id, @PathVariable Long imagenId,
                                         @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String etag) {
        var archivo = imagenes.contenido(id, imagenId);
        String propio = "\"" + archivo.sha256() + "\"";
        var cache = CacheControl.noCache().cachePrivate();
        if (propio.equals(etag)) return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(propio).cacheControl(cache).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(archivo.tipoMime()))
                .eTag(propio)
                .cacheControl(cache)
                .header("X-Content-Type-Options", "nosniff")
                .body(archivo.contenido());
    }

    @PutMapping("/{id}/imagenes/orden")
    public ProductoDetalle reordenar(@PathVariable Long id, @Valid @RequestBody OrdenImagenesRequest req) {
        return imagenes.reordenar(id, req.ids());
    }

    @DeleteMapping("/{id}/imagenes/{imagenId}")
    public ProductoDetalle eliminarImagen(@PathVariable Long id, @PathVariable Long imagenId) {
        return imagenes.eliminar(id, imagenId);
    }

    // --- Importación CSV --------------------------------------------------------------

    @PostMapping(path = "/importacion/validar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportacionProductos.Resultado validarImportacion(@RequestPart("archivo") MultipartFile archivo)
            throws IOException {
        return importacion.validar(archivo.getBytes());
    }

    @PostMapping(path = "/importacion", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportacionProductos.Resultado importar(@RequestPart("archivo") MultipartFile archivo,
                                                   @RequestParam(defaultValue = "false") boolean actualizarExistentes)
            throws IOException {
        return importacion.importar(archivo.getBytes(), actualizarExistentes);
    }
}
