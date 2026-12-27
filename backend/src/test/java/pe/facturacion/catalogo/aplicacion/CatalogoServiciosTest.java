package pe.facturacion.catalogo.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import pe.facturacion.catalogo.dominio.Categoria;
import pe.facturacion.catalogo.dominio.ImagenContenido;
import pe.facturacion.catalogo.dominio.Producto;
import pe.facturacion.catalogo.infra.CategoriaRepository;
import pe.facturacion.catalogo.infra.ImagenContenidoRepository;
import pe.facturacion.catalogo.infra.ProductoImagenRepository;
import pe.facturacion.catalogo.infra.ProductoRepository;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.ContextoUsuario;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ALMACEN_10;
import static pe.facturacion.Fixtures.VENDEDOR_10;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.catalogo.dominio.ProductoTest.datos;

/** Casos de uso del catálogo con repositorios simulados: permisos, unicidad e imágenes. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CatalogoServiciosTest {

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0};

    @Mock CategoriaRepository categorias;
    @Mock ProductoRepository productos;
    @Mock ProductoImagenRepository imagenes;
    @Mock ImagenContenidoRepository contenidos;
    @Mock ContextoUsuario contexto;

    CategoriaService categoriaService;
    ProductoService productoService;
    ImagenProductoService imagenService;

    @BeforeEach
    void preparar() {
        PoliticaCatalogo politica = new PoliticaCatalogo();
        categoriaService = new CategoriaService(categorias, productos, contexto, politica);
        productoService = new ProductoService(productos, imagenes, categorias, contexto, politica);
        imagenService = new ImagenProductoService(productos, contenidos, contexto, politica);
        when(contexto.usuario()).thenReturn(ALMACEN_10);
        when(categorias.save(any())).thenAnswer(i -> conId(i.getArgument(0), 7L));
        when(productos.save(any())).thenAnswer(i -> conId(i.getArgument(0), 1L));
    }

    // --- Categorías ----------------------------------------------------------------

    @Test
    void categoriasConNombreUnicoYSinBorrarSiTienenProductos() {
        assertThat(categoriaService.crear("Bebidas", null).getId()).isEqualTo(7L);
        when(categorias.existsByNombre("Bebidas")).thenReturn(true);
        assertThatThrownBy(() -> categoriaService.crear("Bebidas", null)).isInstanceOf(ConflictoException.class);

        Categoria c = conId(Categoria.crear("Snacks", null), 8L);
        when(categorias.findById(8L)).thenReturn(Optional.of(c));
        Categoria editada = categoriaService.actualizar(8L, 0L, "Piqueos", "Salados", false);
        assertThat(editada.getNombre()).isEqualTo("Piqueos");
        assertThat(editada.isActivo()).isFalse();
        categoriaService.actualizar(8L, null, "Piqueos", null, true);
        assertThat(c.isActivo()).isTrue();
        when(categorias.existsByNombreAndIdNot("Bebidas", 8L)).thenReturn(true);
        assertThatThrownBy(() -> categoriaService.actualizar(8L, null, "Bebidas", null, null)).isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> categoriaService.actualizar(8L, 5L, "X", null, null)).isInstanceOf(ConflictoException.class);

        when(productos.existsByCategoriaId(8L)).thenReturn(true);
        assertThatThrownBy(() -> categoriaService.eliminar(8L)).hasMessageContaining("desactívala");
        when(productos.existsByCategoriaId(8L)).thenReturn(false);
        categoriaService.eliminar(8L);
        verify(categorias).delete(c);

        assertThat(categoriaService.obtener(8L)).isSameAs(c);
        assertThatThrownBy(() -> categoriaService.obtener(99L)).isInstanceOf(NoEncontradoException.class);
        when(categorias.buscar(any(), anyBoolean(), any())).thenReturn(Page.empty());
        assertThat(categoriaService.listar("beb", true, Pageable.unpaged())).isEmpty();
        verify(categorias).buscar("%beb%", true, Pageable.unpaged());
    }

    @Test
    void unVendedorVePeroNoEditaElCatalogo() {
        when(contexto.usuario()).thenReturn(VENDEDOR_10);
        assertThatThrownBy(() -> categoriaService.crear("X", null)).isInstanceOf(PermisoDenegadoException.class);
        assertThatThrownBy(() -> productoService.crear(datos("A1"), null)).isInstanceOf(PermisoDenegadoException.class);
        assertThatThrownBy(() -> imagenService.agregar(1L, "a.png", PNG)).isInstanceOf(PermisoDenegadoException.class);
        verify(productos, never()).save(any());
    }

    // --- Productos -------------------------------------------------------------------

    @Test
    void productosConCodigoUnicoYCategoriaDeLaEmpresa() {
        Categoria bebidas = conId(Categoria.crear("Bebidas", null), 7L);
        when(categorias.findById(7L)).thenReturn(Optional.of(bebidas));
        var creado = productoService.crear(datos("A1"), 7L);
        assertThat(creado.categoria().nombre()).isEqualTo("Bebidas");
        assertThat(creado.unidad()).isEqualTo("NIU");

        when(productos.existsByCodigo("A1")).thenReturn(true);
        assertThatThrownBy(() -> productoService.crear(datos("A1"), null)).isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> productoService.crear(datos("B1"), 99L)).isInstanceOf(NoEncontradoException.class);

        Producto p = conId(Producto.crear(datos("A1"), null), 1L);
        when(productos.findById(1L)).thenReturn(Optional.of(p));
        var editado = productoService.actualizar(1L, 0L, datos("A2"), 7L, false);
        assertThat(editado.codigo()).isEqualTo("A2");
        assertThat(editado.activo()).isFalse();
        productoService.actualizar(1L, null, datos("A2"), null, true);
        assertThat(p.isActivo()).isTrue();
        when(productos.existsByCodigoAndIdNot("A3", 1L)).thenReturn(true);
        assertThatThrownBy(() -> productoService.actualizar(1L, null, datos("A3"), null, null)).isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> productoService.obtener(2L)).isInstanceOf(NoEncontradoException.class);
        assertThat(productoService.obtener(1L).codigo()).isEqualTo("A2");
    }

    @Test
    void elListadoTraeLaImagenPrincipalEnUnaSolaConsulta() {
        Producto p1 = conId(Producto.crear(datos("A1"), null), 1L);
        Producto p2 = conId(Producto.crear(datos("A2"), null), 2L);
        when(productos.buscar(any(), any(), anyBoolean(), any())).thenReturn(new PageImpl<>(List.of(p1, p2)));
        when(imagenes.principales(List.of(1L, 2L))).thenReturn(List.of(principal(1L, 50L)));

        var pagina = productoService.listar(null, null, false, Pageable.unpaged());
        assertThat(pagina.getContent()).extracting(Vistas.ProductoFila::imagenPrincipalId).containsExactly(50L, null);

        when(productos.buscar(any(), any(), anyBoolean(), any())).thenReturn(Page.empty());
        assertThat(productoService.listar("x", 7L, true, Pageable.unpaged())).isEmpty();
        verify(imagenes).principales(any());
    }

    private static ProductoImagenRepository.Principal principal(Long producto, Long imagen) {
        return new ProductoImagenRepository.Principal() {
            public Long getProductoId() { return producto; }
            public Long getImagenId() { return imagen; }
        };
    }

    // --- Imágenes ------------------------------------------------------------------

    @Test
    void subeServiReordenaYBorraImagenes() {
        Producto p = conId(Producto.crear(datos("A1"), null), 1L);
        when(productos.findById(1L)).thenReturn(Optional.of(p));
        long[] siguiente = {100};
        // Simula el flush que asigna el id a la imagen nueva
        doAnswer(i -> {
            p.getImagenes().stream().filter(im -> im.getId() == null).forEach(im -> conId(im, siguiente[0]++));
            return null;
        }).when(productos).flush();

        var a = imagenService.agregar(1L, "a.png", PNG);
        var b = imagenService.agregar(1L, "b.png", PNG);
        assertThat(a.id()).isEqualTo(100L);
        assertThat(b.orden()).isEqualTo(2);
        verify(contenidos, org.mockito.Mockito.times(2)).save(any(ImagenContenido.class));

        when(contenidos.findById(100L)).thenReturn(Optional.of(new ImagenContenido(p.imagen(100L), PNG)));
        var archivo = imagenService.contenido(1L, 100L);
        assertThat(archivo.tipoMime()).isEqualTo("image/png");
        assertThat(archivo.contenido()).isEqualTo(PNG);
        assertThatThrownBy(() -> imagenService.contenido(1L, 101L)).isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> imagenService.contenido(1L, 999L)).isInstanceOf(NoEncontradoException.class);

        var reordenado = imagenService.reordenar(1L, List.of(101L, 100L));
        assertThat(reordenado.imagenes()).extracting(Vistas.ImagenVista::id).containsExactly(101L, 100L);

        var trasBorrar = imagenService.eliminar(1L, 101L);
        assertThat(trasBorrar.imagenes()).extracting(Vistas.ImagenVista::orden).containsExactly(1);
        assertThatThrownBy(() -> imagenService.agregar(2L, "x.png", PNG)).isInstanceOf(NoEncontradoException.class);
    }
}
