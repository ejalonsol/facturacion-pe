package pe.facturacion.catalogo.dominio;

import pe.facturacion.common.dominio.ImagenValidada;
import org.junit.jupiter.api.Test;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static pe.facturacion.Fixtures.conId;

public class ProductoTest {

    public static DatosProducto datos(String codigo) {
        return new DatosProducto(codigo, "Gaseosa", UnidadMedida.UNIDAD, AfectacionIgv.GRAVADO,
                true, new BigDecimal("10"), null);
    }

    static ImagenValidada imagen(String nombre) {
        return new ImagenValidada(nombre, "image/png", new byte[]{1, 2, 3}, "a".repeat(64));
    }

    @Test
    void normalizaYValidaSusDatos() {
        DatosProducto d = new DatosProducto(" gas-1 ", " Gaseosa ", UnidadMedida.SERVICIO, AfectacionIgv.EXONERADO,
                true, BigDecimal.ONE, CodigoDetraccion.DEMAS_SERVICIOS);
        assertThat(d.codigo()).isEqualTo("GAS-1");
        assertThat(d.descripcion()).isEqualTo("Gaseosa");
        assertThat(d.controlaStock()).as("un servicio no tiene stock").isFalse();
        assertThat(d.stockMinimo()).isNull();

        assertThatThrownBy(() -> datosCon(" ", "x", null)).hasMessageContaining("código");
        assertThatThrownBy(() -> datosCon("X".repeat(31), "x", null)).hasMessageContaining("30");
        assertThatThrownBy(() -> datosCon("X", "", null)).hasMessageContaining("descripción");
        assertThatThrownBy(() -> datosCon("X", "d".repeat(251), null)).hasMessageContaining("250");
        assertThatThrownBy(() -> datosCon("X", "x", new BigDecimal("-1"))).hasMessageContaining("stock");
        assertThatThrownBy(() -> new DatosProducto("X", "x", null, AfectacionIgv.GRAVADO, true, null, null))
                .hasMessageContaining("unidad");
        assertThatThrownBy(() -> new DatosProducto("X", "x", UnidadMedida.UNIDAD, null, true, null, null))
                .hasMessageContaining("afectación");
    }

    private static DatosProducto datosCon(String codigo, String desc, BigDecimal minimo) {
        return new DatosProducto(codigo, desc, UnidadMedida.UNIDAD, AfectacionIgv.GRAVADO, true, minimo, null);
    }

    @Test
    void elPrecioDeVentaLoFijaLaCompraConElMargen() {
        Producto p = Producto.crear(datos("A1"), null);
        assertThat(p.tienePrecioVenta()).as("sin compras no hay precio").isFalse();
        assertThat(p.getPrecioVenta()).isNull();

        // Comprado a S/ 118,00 con IGV y margen 40 %: S/ 165,20 con IGV
        BigDecimal propuesto = PrecioVenta.desdeCompra(new BigDecimal("118.00"), new BigDecimal("40"));
        assertThat(propuesto).isEqualByComparingTo("165.20");
        assertThat(propuesto.scale()).isEqualTo(2);
        p.fijarPrecioVenta(propuesto);
        assertThat(p.tienePrecioVenta()).isTrue();
        assertThat(p.getPrecioVenta()).isEqualByComparingTo("165.20");
        // Al comprar se puede escribir otro precio
        p.fijarPrecioVenta(new BigDecimal("160"));
        assertThat(p.getPrecioVenta()).isEqualByComparingTo("160");

        assertThat(PrecioVenta.desdeCompra(new BigDecimal("2.345"), new BigDecimal("40"))).isEqualByComparingTo("3.28");
        assertThat(PrecioVenta.desdeCompra(new BigDecimal("10"), BigDecimal.ZERO)).isEqualByComparingTo("10.00");
        assertThat(PrecioVenta.desdeCompra(new BigDecimal("10"), new BigDecimal("12.5"))).isEqualByComparingTo("11.25");
        assertThatThrownBy(() -> PrecioVenta.desdeCompra(new BigDecimal("-1"), BigDecimal.TEN)).hasMessageContaining("compra");
        assertThatThrownBy(() -> PrecioVenta.desdeCompra(null, BigDecimal.TEN)).isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> PrecioVenta.desdeCompra(BigDecimal.ONE, new BigDecimal("-5"))).hasMessageContaining("margen");
        assertThatThrownBy(() -> PrecioVenta.desdeCompra(BigDecimal.ONE, null)).hasMessageContaining("margen");
        assertThatThrownBy(() -> p.fijarPrecioVenta(new BigDecimal("-1"))).hasMessageContaining("negativo");
        assertThatThrownBy(() -> p.fijarPrecioVenta(null)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void creaActualizaYCambiaEstado() {
        Categoria bebidas = Categoria.crear(" Bebidas ", " ");
        Producto p = Producto.crear(datos("A1"), bebidas);
        assertThat(p.getCategoria().getNombre()).isEqualTo("Bebidas");
        assertThat(p.getCategoria().getDescripcion()).isNull();
        assertThat(p.isActivo()).isTrue();
        assertThat(p.getUnidad()).isEqualTo(UnidadMedida.UNIDAD);
        assertThat(p.getAfectacion()).isEqualTo(AfectacionIgv.GRAVADO);
        assertThat(p.isControlaStock()).isTrue();
        assertThat(p.getStockMinimo()).isEqualByComparingTo("10");
        assertThat(p.getDetraccion()).isNull();
        p.actualizar(datos("B2"), null);
        assertThat(p.getCodigo()).isEqualTo("B2");
        assertThat(p.getDescripcion()).isEqualTo("Gaseosa");
        assertThat(p.getCategoria()).isNull();
        p.desactivar();
        assertThat(p.isActivo()).isFalse();
        p.activar();
        assertThat(p.isActivo()).isTrue();

        bebidas.desactivar();
        assertThat(bebidas.isActivo()).isFalse();
        bebidas.activar();
        assertThat(bebidas.isActivo()).isTrue();
        assertThatThrownBy(() -> Categoria.crear(" ", null)).hasMessageContaining("nombre");
    }

    @Test
    void comoMaximoTresImagenesYLaPrimeraEsLaPrincipal() {
        Producto p = Producto.crear(datos("A1"), null);
        ProductoImagen a = conId(p.agregarImagen(imagen("a.png")), 1L);
        conId(p.agregarImagen(imagen("b.png")), 2L);
        conId(p.agregarImagen(imagen("c.png")), 3L);
        assertThat(a.getOrden()).isEqualTo(1);
        assertThat(a.getProducto()).isSameAs(p);
        assertThat(a.getNombreArchivo()).isEqualTo("a.png");
        assertThat(a.getTipoMime()).isEqualTo("image/png");
        assertThat(a.getTamanoBytes()).isEqualTo(3);
        assertThat(a.getSha256()).hasSize(64);
        assertThat(p.getImagenes()).extracting(ProductoImagen::getOrden).containsExactly(1, 2, 3);

        assertThatThrownBy(() -> p.agregarImagen(imagen("d.png")))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("3 imágenes");
    }

    @Test
    void reordenaEnDosPasosYQuitaImagenes() {
        Producto p = Producto.crear(datos("A1"), null);
        for (long i = 1; i <= 3; i++) conId(p.agregarImagen(imagen(i + ".png")), i);

        p.liberarOrden();
        assertThat(p.getImagenes()).allMatch(i -> i.getOrden() == null);
        p.ordenarImagenes(List.of(3L, 1L, 2L));
        assertThat(p.idsDeImagenes()).containsExactly(3L, 1L, 2L);
        assertThat(p.imagen(3L).getOrden()).isEqualTo(1);

        assertThatThrownBy(() -> p.ordenarImagenes(List.of(1L, 2L))).hasMessageContaining("una sola vez");
        assertThatThrownBy(() -> p.ordenarImagenes(List.of(1L, 1L, 2L))).hasMessageContaining("una sola vez");
        assertThatThrownBy(() -> p.imagen(9L)).isInstanceOf(NoEncontradoException.class);

        p.quitarImagen(3L);
        assertThat(p.getImagenes()).hasSize(2).allMatch(i -> i.getOrden() == null);
        p.ordenarImagenes(List.of(1L, 2L));
        assertThat(p.idsDeImagenes()).containsExactly(1L, 2L);
        // Tras quitar una, la siguiente imagen va al final
        assertThat(conId(p.agregarImagen(imagen("n.png")), 4L).getOrden()).isEqualTo(3);
    }
}
