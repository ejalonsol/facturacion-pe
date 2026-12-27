package pe.facturacion.inventario.aplicacion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido.ProductoResumen;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.inventario.dominio.Almacen;
import pe.facturacion.inventario.dominio.Movimiento;
import pe.facturacion.inventario.dominio.Saldo;
import pe.facturacion.inventario.dominio.Sentido;
import pe.facturacion.inventario.dominio.Stock;
import pe.facturacion.inventario.infra.AlmacenRepository;
import pe.facturacion.inventario.infra.MovimientoRepository;
import pe.facturacion.inventario.infra.StockRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lecturas del inventario: stock por almacén, movimientos, kardex valorizado (formato 13.1 de SUNAT) y
 * valorización a una fecha. Quien no ve costos (Ventas) recibe el stock sin costo ni valor.
 */
@Service
@Transactional(readOnly = true)
public class ConsultasInventario {

    public record Ref(Long id, String codigo, String descripcion) {}

    /** costoPromedio y valor son null para quien no ve costos. */
    public record StockFila(Long id, Ref producto, String unidad, Ref almacen, BigDecimal cantidad, BigDecimal stockMinimo,
                            boolean bajoMinimo, BigDecimal costoPromedio, BigDecimal valor) {}

    public record MovimientoFila(Long id, LocalDate fecha, Ref producto, Ref almacen, String operacion,
                                 String operacionDescripcion, Sentido sentido, BigDecimal cantidad,
                                 BigDecimal costoUnitario, BigDecimal valor, BigDecimal saldoCantidad,
                                 BigDecimal saldoCostoPromedio, BigDecimal saldoValor, String origen, Long origenId,
                                 String referencia, boolean anulado) {}

    public record Importe(BigDecimal cantidad, BigDecimal costoUnitario, BigDecimal total) {}

    /** Una fila del kardex: la entrada o la salida, y el saldo final. */
    public record FilaKardex(LocalDate fecha, String referencia, String operacion, String operacionDescripcion,
                             Importe entrada, Importe salida, Importe saldo) {}

    public record KardexVista(Ref producto, String unidad, Ref almacen, LocalDate desde, LocalDate hasta,
                              Importe saldoInicial, List<FilaKardex> filas, Importe totalEntradas,
                              Importe totalSalidas, Importe saldoFinal) {}

    /** categoria: el nombre, o null si el producto no tiene. */
    public record ValorizacionFila(Ref producto, String unidad, String categoria, Ref almacen, BigDecimal cantidad,
                                   BigDecimal costoPromedio, BigDecimal valor) {}

    public record Valorizacion(LocalDate fecha, Ref almacen, List<ValorizacionFila> filas, BigDecimal total) {}

    /** Filtro por categoría: todas, los productos sin categoría o una categoría. */
    public sealed interface FiltroCategoria {
        FiltroCategoria TODAS = new Todas();
        FiltroCategoria SIN_CATEGORIA = new SinCategoria();

        boolean incluye(ProductoResumen p);

        record Todas() implements FiltroCategoria {
            public boolean incluye(ProductoResumen p) { return true; }
        }
        record SinCategoria() implements FiltroCategoria {
            public boolean incluye(ProductoResumen p) { return p != null && p.categoriaId() == null; }
        }
        record Una(long id) implements FiltroCategoria {
            public boolean incluye(ProductoResumen p) { return p != null && p.categoriaId() != null && p.categoriaId() == id; }
        }
    }

    private final StockRepository stocks;
    private final MovimientoRepository movimientos;
    private final AlmacenRepository almacenes;
    private final CatalogoCompartido catalogo;
    private final ContextoUsuario contexto;
    private final PoliticaInventario politica;

    public ConsultasInventario(StockRepository stocks, MovimientoRepository movimientos, AlmacenRepository almacenes,
                               CatalogoCompartido catalogo, ContextoUsuario contexto, PoliticaInventario politica) {
        this.stocks = stocks;
        this.movimientos = movimientos;
        this.almacenes = almacenes;
        this.catalogo = catalogo;
        this.contexto = contexto;
        this.politica = politica;
    }

    public Page<StockFila> stock(Long almacenId, String q, boolean bajoMinimo, boolean conSaldo, Pageable pageable) {
        contexto.empresaId();
        boolean costos = politica.veCostos(contexto.usuario());
        Page<Stock> pagina = stocks.buscar(almacenId, Textos.patronBusqueda(q), bajoMinimo, conSaldo, pageable);
        Map<Long, ProductoResumen> productos = catalogo.resumenes(pagina.map(Stock::getProductoId).toList());
        Map<Long, Almacen> alms = almacenes(pagina.map(Stock::getAlmacenId).toList());
        return pagina.map(s -> {
            ProductoResumen p = productos.get(s.getProductoId());
            boolean bajo = p != null && p.stockMinimo() != null && s.getCantidad().compareTo(p.stockMinimo()) < 0;
            return new StockFila(s.getId(), ref(p, s.getProductoId()), p == null ? null : p.unidad(), ref(alms.get(s.getAlmacenId())),
                    s.getCantidad(), p == null ? null : p.stockMinimo(), bajo,
                    costos ? s.getCostoPromedio() : null, costos ? dinero(s.getValor()) : null);
        });
    }

    public Page<MovimientoFila> movimientos(Long almacenId, Long productoId, LocalDate desde, LocalDate hasta,
                                            Pageable pageable) {
        valorizado();
        Page<Movimiento> pagina = movimientos.buscar(almacenId, productoId, desde, hasta, pageable);
        Map<Long, ProductoResumen> productos = catalogo.resumenes(pagina.map(Movimiento::getProductoId).toList());
        Map<Long, Almacen> alms = almacenes(pagina.map(Movimiento::getAlmacenId).toList());
        return pagina.map(m -> new MovimientoFila(m.getId(), m.getFecha(), ref(productos.get(m.getProductoId()), m.getProductoId()),
                ref(alms.get(m.getAlmacenId())), m.getOperacion().codigo(), m.getOperacion().descripcion(), m.getSentido(),
                m.getCantidad(), m.getCostoUnitario(), dinero(m.getValor()), m.saldo().cantidad(), m.saldo().costoPromedio(),
                dinero(m.saldo().valor()), m.getOrigen().name(), m.getOrigenId(), m.getReferencia(), m.isAnulado()));
    }

    public KardexVista kardex(Long productoId, Long almacenId, LocalDate desde, LocalDate hasta) {
        valorizado();
        if (productoId == null || almacenId == null) throw new ReglaNegocioException("Elige el producto y el almacén");
        if (desde == null || hasta == null || hasta.isBefore(desde)) throw new ReglaNegocioException("Revisa el rango de fechas");
        ProductoResumen p = catalogo.resumenes(List.of(productoId)).get(productoId);
        if (p == null) throw new NoEncontradoException("Producto");
        Almacen a = almacenes.findById(almacenId).orElseThrow(() -> new NoEncontradoException("Almacén"));
        Saldo inicial = movimientos.anteriores(productoId, almacenId, desde, PageRequest.of(0, 1)).stream()
                .findFirst().map(Movimiento::saldo).orElse(Saldo.CERO);
        List<Movimiento> ms = movimientos.entre(productoId, almacenId, desde, hasta);
        BigDecimal cantE = BigDecimal.ZERO, valE = BigDecimal.ZERO, cantS = BigDecimal.ZERO, valS = BigDecimal.ZERO;
        List<FilaKardex> filas = new ArrayList<>();
        for (Movimiento m : ms) {
            Importe mov = new Importe(m.getCantidad(), m.getCostoUnitario(), dinero(m.getValor()));
            boolean entra = m.getSentido() == Sentido.ENTRADA;
            if (entra) { cantE = cantE.add(m.getCantidad()); valE = valE.add(m.getValor()); }
            else { cantS = cantS.add(m.getCantidad()); valS = valS.add(m.getValor()); }
            filas.add(new FilaKardex(m.getFecha(), m.getReferencia(), m.getOperacion().codigo(), m.getOperacion().descripcion(),
                    entra ? mov : null, entra ? null : mov, importe(m.saldo())));
        }
        Saldo fin = ms.isEmpty() ? inicial : ms.get(ms.size() - 1).saldo();
        return new KardexVista(ref(p, productoId), p.unidad(), ref(a), desde, hasta, importe(inicial), filas,
                new Importe(cantE, null, dinero(valE)), new Importe(cantS, null, dinero(valS)), importe(fin));
    }

    public Valorizacion valorizacion(LocalDate fecha, Long almacenId) {
        return valorizacion(fecha, almacenId, FiltroCategoria.TODAS);
    }

    public Valorizacion valorizacion(LocalDate fecha, Long almacenId, FiltroCategoria categoria) {
        valorizado();
        if (fecha == null) throw new ReglaNegocioException("Indica la fecha");
        Almacen filtro = almacenId == null ? null
                : almacenes.findById(almacenId).orElseThrow(() -> new NoEncontradoException("Almacén"));
        List<Movimiento> ultimos = movimientos.ultimosHasta(fecha, almacenId).stream()
                .filter(m -> m.saldo().cantidad().signum() > 0).toList();
        Map<Long, ProductoResumen> productos = catalogo.resumenes(ultimos.stream().map(Movimiento::getProductoId).toList());
        ultimos = ultimos.stream().filter(m -> categoria.incluye(productos.get(m.getProductoId()))).toList();
        Map<Long, Almacen> alms = almacenes(ultimos.stream().map(Movimiento::getAlmacenId).toList());
        List<ValorizacionFila> filas = ultimos.stream().map(m -> {
            ProductoResumen p = productos.get(m.getProductoId());
            return new ValorizacionFila(ref(p, m.getProductoId()), p == null ? null : p.unidad(),
                    p == null ? null : p.categoria(), ref(alms.get(m.getAlmacenId())),
                    m.saldo().cantidad(), m.saldo().costoPromedio(), dinero(m.saldo().valor()));
        }).toList();
        BigDecimal total = filas.stream().map(ValorizacionFila::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Valorizacion(fecha, filtro == null ? null : ref(filtro), filas, total);
    }

    private void valorizado() {
        contexto.empresaId();
        politica.comprobarConsultaValorizada(contexto.usuario());
    }

    private Map<Long, Almacen> almacenes(Collection<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return almacenes.findAllById(ids.stream().distinct().toList()).stream()
                .collect(Collectors.toMap(Almacen::getId, Function.identity()));
    }

    private static Importe importe(Saldo s) {
        return new Importe(s.cantidad(), s.costoPromedio(), dinero(s.valor()));
    }

    /** Los valores se llevan con 6 decimales; se muestran a céntimos. */
    static BigDecimal dinero(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static Ref ref(ProductoResumen p, Long id) {
        return p == null ? new Ref(id, "?", "Producto " + id) : new Ref(p.id(), p.codigo(), p.descripcion());
    }

    private static Ref ref(Almacen a) {
        return a == null ? null : new Ref(a.getId(), a.getCodigo(), a.getNombre());
    }
}
