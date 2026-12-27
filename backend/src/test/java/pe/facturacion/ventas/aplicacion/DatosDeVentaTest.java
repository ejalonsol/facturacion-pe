package pe.facturacion.ventas.aplicacion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido.ProductoResumen;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.common.dominio.DocumentoIdentidad;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.TipoDocumento;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.empresa.aplicacion.TipoCambioService;
import pe.facturacion.empresa.dominio.TipoCambio;
import pe.facturacion.terceros.aplicacion.ClienteService;
import pe.facturacion.terceros.dominio.Cliente;
import pe.facturacion.terceros.dominio.DatosTercero;
import pe.facturacion.ventas.aplicacion.DatosDeVenta.LineaPedida;
import pe.facturacion.ventas.dominio.LineaNueva;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;
import static pe.facturacion.Fixtures.conId;
import static pe.facturacion.ventas.dominio.Ventas.HOY;

@ExtendWith(MockitoExtension.class)
class DatosDeVentaTest {

    @Mock ClienteService clientes;
    @Mock CatalogoCompartido catalogo;
    @Mock TipoCambioService tiposCambio;

    private DatosDeVenta datos() {
        return new DatosDeVenta(clientes, catalogo, tiposCambio);
    }

    @Test
    void clienteDelMaestroOVarios() {
        Cliente c = conId(Cliente.registrar(DocumentoIdentidad.de(TipoDocumento.RUC, "20100070970"),
                new DatosTercero("Cliente SAC", "Av. Lima", "c@test.pe", null)), 3L);
        when(clientes.obtener(3L)).thenReturn(c);
        var copia = datos().cliente(3L, "ignorado");
        assertThat(copia.tieneRuc()).isTrue();
        assertThat(copia.getEmail()).isEqualTo("c@test.pe");
        assertThat(datos().cliente(null, null).getNombre()).isEqualTo("CLIENTES VARIOS");
        c.desactivar();
        assertThatThrownBy(() -> datos().cliente(3L, null)).hasMessageContaining("inactivo");
    }

    @Test
    void tipoDeCambioDelDia() {
        assertThat(datos().tipoCambio(Moneda.SOLES, HOY)).isEqualByComparingTo("1");
        when(tiposCambio.delDia(HOY)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> datos().tipoCambio(Moneda.DOLARES, HOY)).hasMessageContaining("15/12/2026");
        when(tiposCambio.delDia(HOY)).thenReturn(Optional.of(TipoCambio.registrar(HOY, new BigDecimal("3.79"), new BigDecimal("3.8"), HOY)));
        assertThat(datos().tipoCambio(Moneda.DOLARES, HOY)).isEqualByComparingTo("3.8");
    }

    @Test
    void soloProductosActivosYConPrecio() {
        ProductoResumen gas = new ProductoResumen(9L, "GAS", "Gaseosa", "NIU", AfectacionIgv.GRAVADO, true, null,
                new BigDecimal("8.26"), true, null, null, null);
        ProductoResumen sinPrecio = new ProductoResumen(8L, "NUEVO", "Nuevo", "NIU", AfectacionIgv.GRAVADO, true, null, null, true, null, null, null);
        ProductoResumen inactivo = new ProductoResumen(7L, "VIEJO", "Viejo", "NIU", AfectacionIgv.GRAVADO, true, null, BigDecimal.ONE, false, null, null, null);
        when(catalogo.resumenes(anyCollection())).thenReturn(Map.of(9L, gas, 8L, sinPrecio, 7L, inactivo));
        List<LineaNueva> l = datos().lineas(List.of(new LineaPedida(9L, BigDecimal.ONE, null),
                new LineaPedida(9L, BigDecimal.ONE, new BigDecimal("9"))), new BigDecimal("3.8"));
        assertThat(l.get(0).precioUnitario()).as("8,26 ÷ 3,8 en dólares").isEqualByComparingTo("2.17");
        assertThat(l.get(1).precioUnitario()).isEqualByComparingTo("9");
        assertThat(l.get(0).concepto().codigo()).isEqualTo("GAS");
        assertThatThrownBy(() -> datos().lineas(List.of(new LineaPedida(8L, BigDecimal.ONE, BigDecimal.ONE)), BigDecimal.ONE))
                .hasMessageContaining("aún no tiene precio");
        assertThatThrownBy(() -> datos().lineas(List.of(new LineaPedida(7L, BigDecimal.ONE, null)), BigDecimal.ONE))
                .hasMessageContaining("inactivo");
        assertThatThrownBy(() -> datos().lineas(List.of(new LineaPedida(6L, BigDecimal.ONE, null)), BigDecimal.ONE))
                .isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> datos().lineas(List.of(new LineaPedida(null, BigDecimal.ONE, null)), BigDecimal.ONE))
                .hasMessageContaining("elige el producto");
        assertThatThrownBy(() -> datos().lineas(List.of(), BigDecimal.ONE)).hasMessageContaining("al menos");
    }

    @Test
    void calendarioDeEmision() {
        CalendarioVentas cal = new CalendarioVentas(VentaServiceTest.RELOJ);
        cal.comprobarEmision(HOY.minusDays(3), 3);
        assertThatThrownBy(() -> cal.comprobarEmision(HOY.minusDays(4), 3)).hasMessageContaining("12/12/2026");
        assertThatThrownBy(() -> cal.comprobarEmision(HOY.minusDays(1), 0)).hasMessageContaining("la de hoy");
        assertThatThrownBy(() -> cal.comprobarEmision(null, 3)).hasMessageContaining("fecha");
    }
}
