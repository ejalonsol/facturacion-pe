package pe.facturacion.catalogo.aplicacion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import pe.facturacion.catalogo.dominio.Categoria;
import pe.facturacion.catalogo.dominio.Producto;
import pe.facturacion.catalogo.dominio.UnidadMedida;
import pe.facturacion.catalogo.infra.CategoriaRepository;
import pe.facturacion.catalogo.infra.ProductoRepository;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.ALMACEN_10;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.catalogo.dominio.ProductoTest.datos;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ImportacionProductosTest {

    static final String CABECERA = "codigo;descripcion;categoria;unidad;afectacion;controla_stock;stock_minimo\n";

    @Mock ProductoRepository productos;
    @Mock CategoriaRepository categorias;
    @Mock ContextoUsuario contexto;
    ImportacionProductos importacion;
    List<Producto> guardados = new ArrayList<>();

    @BeforeEach
    void preparar() {
        importacion = new ImportacionProductos(productos, categorias, contexto, new PoliticaCatalogo());
        when(contexto.usuario()).thenReturn(ALMACEN_10);
        when(categorias.findAll()).thenReturn(List.of(conId(Categoria.crear("Bebidas", null), 1L)));
        when(categorias.save(any())).thenAnswer(i -> i.getArgument(0));
        when(productos.save(any())).thenAnswer(i -> { guardados.add(i.getArgument(0)); return i.getArgument(0); });
    }

    private static byte[] csv(String filas) {
        return (CABECERA + filas).getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void informaCadaFilaConErrorYNoImportaNada() {
        byte[] archivo = csv("""
                A1;Agua;Bebidas;NIU;Gravado;sí;24
                A2;Papas;Snacks;Kilo;10;si;
                A3;Chicle;;NIU;99;si;
                A1;Repetida;;NIU;10;si;
                A4;Té;;NIU;10;si;abc
                A5;Café;;NIU;10;tal vez;
                ;Sin código;;NIU;10;;
                A6;Mínimo negativo;;NIU;10;si;-3
                """);
        var r = importacion.importar(archivo, true);
        assertThat(r.filas()).isEqualTo(8);
        assertThat(r.importados()).isZero();
        assertThat(r.errores()).extracting(ImportacionProductos.ErrorFila::fila).containsExactly(3, 4, 5, 6, 7, 8, 9);
        assertThat(r.errores().get(0).mensaje()).contains("unidad");
        assertThat(r.errores().get(2).mensaje()).contains("repetido");
        verify(productos, never()).save(any());
        verify(categorias, never()).save(any());
    }

    @Test
    void importaCreandoCategoriasYActualizaSoloSiSePide() {
        Producto existente = conId(Producto.crear(datos("A1"), null), 1L);
        when(productos.findByCodigoIn(any())).thenReturn(List.of(existente));
        byte[] archivo = ("\uFEFF" + CABECERA + """
                A1;"Agua; sin gas";bebidas;Unidad;exonerado;no;
                A2;Papas;Snacks;kgm;10;1;"1.234,50"
                A3;Servicio técnico;Snacks;ZZ;GRAVADO;si;5
                """).getBytes(StandardCharsets.UTF_8);

        var validado = importacion.validar(archivo);
        assertThat(validado.errores()).isEmpty();
        assertThat(validado.nuevos()).isEqualTo(2);
        assertThat(validado.existentes()).isEqualTo(1);
        assertThat(validado.categoriasNuevas()).containsExactly("Snacks");

        var sinActualizar = importacion.importar(archivo, false);
        assertThat(sinActualizar.importados()).isEqualTo(2);
        assertThat(existente.getDescripcion()).isEqualTo("Gaseosa");

        var conActualizar = importacion.importar(archivo, true);
        assertThat(conActualizar.importados()).isEqualTo(3);
        assertThat(existente.getDescripcion()).isEqualTo("Agua; sin gas");
        assertThat(existente.isControlaStock()).isFalse();
        assertThat(existente.getCategoria().getNombre()).isEqualTo("Bebidas");
        Producto servicio = guardados.stream().filter(p -> p.getCodigo().equals("A3")).findFirst().orElseThrow();
        assertThat(servicio.getUnidad()).isEqualTo(UnidadMedida.SERVICIO);
        assertThat(servicio.isControlaStock()).isFalse();
        Producto papas = guardados.stream().filter(p -> p.getCodigo().equals("A2")).findFirst().orElseThrow();
        assertThat(papas.getStockMinimo()).isEqualByComparingTo("1234.5");
        assertThat(papas.getPrecioVenta()).as("el precio lo fija la compra").isNull();
    }

    @Test
    void rechazaArchivosSinCabeceraVaciosOEnormes() {
        assertThatThrownBy(() -> importacion.validar("codigo,descripcion\nA,B".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("Faltan columnas");
        assertThatThrownBy(() -> importacion.validar(new byte[0])).hasMessageContaining("vacío");
        assertThatThrownBy(() -> importacion.validar(csv("A;\"sin cerrar;;NIU;10;;\n"))).hasMessageContaining("comillas");
        String muchas = "X;Y;;NIU;10;;\n".repeat(ImportacionProductos.MAX_FILAS + 1);
        assertThatThrownBy(() -> importacion.validar(csv(muchas))).hasMessageContaining("más de");
    }

    @Test
    void elLectorAceptaComasComillasYSaltosDeLinea() {
        var filas = LectorCsv.leer("a,b,c\r\n1,\"dos, \"\"tres\"\"\",\"x\ny\"\r\n\r\n".getBytes(StandardCharsets.UTF_8));
        assertThat(filas).hasSize(2);
        assertThat(filas.get(1)).containsExactly("1", "dos, \"tres\"", "x\ny");
    }
}
