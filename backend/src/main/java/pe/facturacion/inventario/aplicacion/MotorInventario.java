package pe.facturacion.inventario.aplicacion;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido.ProductoResumen;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.inventario.dominio.Almacen;
import pe.facturacion.inventario.dominio.Kardex;
import pe.facturacion.inventario.dominio.Movimiento;
import pe.facturacion.inventario.dominio.OperacionInventario;
import pe.facturacion.inventario.dominio.OrigenMovimiento;
import pe.facturacion.inventario.dominio.Saldo;
import pe.facturacion.inventario.dominio.Stock;
import pe.facturacion.inventario.dominio.StockInsuficienteException;
import pe.facturacion.inventario.infra.AlmacenRepository;
import pe.facturacion.inventario.infra.MovimientoRepository;
import pe.facturacion.inventario.infra.StockRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Registra entradas y salidas y mantiene el kardex. No aplica permisos: lo usan los casos de uso que ya
 * los comprobaron (compras, ajustes, transferencias y, más adelante, ventas). Corre dentro de su
 * transacción: si algo falla, el documento que lo pidió tampoco se guarda.
 *
 * <p>Tras cada cambio recalcula los saldos desde la fecha afectada. Si con eso cambia el costo de salida
 * de una transferencia, su entrada en el otro almacén toma el costo nuevo y ese almacén se recalcula
 * también.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class MotorInventario {

    /** Producto y cantidad; el costo solo en entradas (null: al costo promedio de esa fecha). */
    public record Linea(Long productoId, BigDecimal cantidad, BigDecimal costoUnitario) {}

    private record Clave(Long productoId, Long almacenId) {}

    private static final int MAX_RECALCULOS = 1000;

    private final MovimientoRepository movimientos;
    private final StockRepository stocks;
    private final AlmacenRepository almacenes;
    private final CatalogoCompartido catalogo;
    private final CalendarioInventario calendario;

    public MotorInventario(MovimientoRepository movimientos, StockRepository stocks, AlmacenRepository almacenes,
                           CatalogoCompartido catalogo, CalendarioInventario calendario) {
        this.movimientos = movimientos;
        this.stocks = stocks;
        this.almacenes = almacenes;
        this.catalogo = catalogo;
        this.calendario = calendario;
    }

    public void entradas(Long almacenId, LocalDate fecha, OperacionInventario op, OrigenMovimiento origen,
                         Long origenId, String referencia, List<Linea> lineas) {
        Map<Long, ProductoResumen> productos = preparar(fecha, lineas, almacenId);
        // Primero el bloqueo: el costo promedio de la fecha se lee ya sin nadie escribiendo ese kardex.
        Map<Clave, Stock> bloqueados = bloquearEnOrden(lineas.stream()
                .map(l -> new Clave(l.productoId(), almacenId)).distinct().toList(), new LinkedHashMap<>());
        List<Movimiento> nuevos = new ArrayList<>();
        for (Linea l : lineas) {
            BigDecimal costo = l.costoUnitario() != null ? l.costoUnitario()
                    : saldoAl(l.productoId(), almacenId, fecha).costoPromedio();
            nuevos.add(Movimiento.entrada(l.productoId(), almacenId, fecha, op, l.cantidad(), costo, origen, origenId, referencia));
        }
        movimientos.saveAll(nuevos);
        recalcular(claves(nuevos), fecha, productos, bloqueados);
    }

    public void salidas(Long almacenId, LocalDate fecha, OperacionInventario op, OrigenMovimiento origen,
                        Long origenId, String referencia, List<Linea> lineas) {
        Map<Long, ProductoResumen> productos = preparar(fecha, lineas, almacenId);
        List<Movimiento> nuevos = lineas.stream()
                .map(l -> Movimiento.salida(l.productoId(), almacenId, fecha, op, l.cantidad(), origen, origenId, referencia))
                .toList();
        movimientos.saveAll(nuevos);
        recalcular(claves(nuevos), fecha, productos);
    }

    /** Sale de un almacén al costo promedio y entra al otro con ese mismo costo. */
    public void transferencia(Long origenAlmacen, Long destinoAlmacen, LocalDate fecha, Long documentoId,
                              String referencia, List<Linea> lineas) {
        Map<Long, ProductoResumen> productos = preparar(fecha, lineas, origenAlmacen);
        almacenActivo(destinoAlmacen);
        List<Movimiento> todos = new ArrayList<>();
        for (Linea l : lineas) {
            Movimiento sale = movimientos.save(Movimiento.salida(l.productoId(), origenAlmacen, fecha,
                    OperacionInventario.TRANSFERENCIA, l.cantidad(), OrigenMovimiento.TRANSFERENCIA, documentoId, referencia));
            Movimiento entra = movimientos.save(Movimiento.entrada(l.productoId(), destinoAlmacen, fecha,
                    OperacionInventario.TRANSFERENCIA, l.cantidad(), null, OrigenMovimiento.TRANSFERENCIA, documentoId, referencia));
            sale.enlazar(entra.getId());
            entra.enlazar(sale.getId());
            todos.add(sale);
            todos.add(entra);
        }
        // Primero el origen: fija el costo de salida que luego toma el destino.
        recalcular(claves(todos), fecha, productos);
    }

    /**
     * Costo unitario con que salió cada producto en un documento, para devolverlo al mismo costo
     * (promedio ponderado si el producto salió en varias líneas).
     */
    public Map<Long, BigDecimal> costosDeSalida(OrigenMovimiento origen, Long origenId) {
        Map<Long, BigDecimal[]> sumas = new HashMap<>();
        for (Movimiento m : movimientos.findByOrigenAndOrigenIdAndAnuladoFalse(origen, origenId)) {
            if (m.getCostoUnitario() == null) continue;
            BigDecimal[] s = sumas.computeIfAbsent(m.getProductoId(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            s[0] = s[0].add(m.getCantidad());
            s[1] = s[1].add(m.getCantidad().multiply(m.getCostoUnitario()));
        }
        Map<Long, BigDecimal> costos = new HashMap<>();
        sumas.forEach((p, s) -> {
            if (s[0].signum() > 0) costos.put(p, s[1].divide(s[0], 6, RoundingMode.HALF_UP));
        });
        return costos;
    }

    /** Retira los movimientos de un documento anulado y recalcula desde su fecha. */
    public void anular(OrigenMovimiento origen, Long origenId) {
        List<Movimiento> suyos = movimientos.findByOrigenAndOrigenIdAndAnuladoFalse(origen, origenId);
        if (suyos.isEmpty()) return;
        LocalDate fecha = suyos.stream().map(Movimiento::getFecha).min(Comparator.naturalOrder()).orElseThrow();
        calendario.comprobarFecha(fecha);
        suyos.forEach(Movimiento::anular);
        Map<Long, ProductoResumen> productos = catalogo.resumenes(suyos.stream().map(Movimiento::getProductoId).toList());
        recalcular(claves(suyos), fecha, productos);
    }

    private Map<Long, ProductoResumen> preparar(LocalDate fecha, List<Linea> lineas, Long almacenId) {
        if (lineas.isEmpty()) throw new ReglaNegocioException("Agrega al menos un producto");
        calendario.comprobarFecha(fecha);
        almacenActivo(almacenId);
        Map<Long, ProductoResumen> productos = catalogo.resumenes(lineas.stream().map(Linea::productoId).toList());
        for (Linea l : lineas) {
            ProductoResumen p = productos.get(l.productoId());
            if (p == null) throw new NoEncontradoException("Producto");
            if (!p.controlaStock()) throw new ReglaNegocioException("«" + p.codigo() + "» no controla stock");
        }
        return productos;
    }

    private Almacen almacenActivo(Long id) {
        Almacen a = almacenes.findById(id).orElseThrow(() -> new NoEncontradoException("Almacén"));
        if (!a.isActivo()) throw new ReglaNegocioException("El almacén " + a.getCodigo() + " está inactivo");
        return a;
    }

    /** Saldo al cierre del día (para dar a una entrada sin costo el promedio de esa fecha). */
    private Saldo saldoAl(Long productoId, Long almacenId, LocalDate fecha) {
        return movimientos.anteriores(productoId, almacenId, fecha.plusDays(1), PageRequest.of(0, 1)).stream()
                .findFirst().map(Movimiento::saldo).orElse(Saldo.CERO);
    }

    private static List<Clave> claves(Collection<Movimiento> ms) {
        return ms.stream().map(m -> new Clave(m.getProductoId(), m.getAlmacenId())).distinct().toList();
    }

    private void recalcular(List<Clave> claves, LocalDate desde, Map<Long, ProductoResumen> productos) {
        recalcular(claves, desde, productos, new LinkedHashMap<>());
    }

    /**
     * Las filas de stock se bloquean antes de leer movimientos: con READ COMMITTED (ver application.yml), lo que
     * se lee después del bloqueo incluye lo que confirmó quien lo tenía antes, y nadie más escribe ese kardex.
     */
    private void recalcular(List<Clave> claves, LocalDate desde, Map<Long, ProductoResumen> productos,
                            Map<Clave, Stock> yaBloqueados) {
        LinkedHashMap<Clave, LocalDate> pendientes = new LinkedHashMap<>();
        claves.forEach(c -> pendientes.merge(c, desde, (a, b) -> a.isBefore(b) ? a : b));
        Map<Clave, Stock> bloqueados = bloquearEnOrden(claves, yaBloqueados);
        int vueltas = 0;
        while (!pendientes.isEmpty()) {
            if (++vueltas > MAX_RECALCULOS) throw new IllegalStateException("El recálculo del kardex no terminó");
            Map.Entry<Clave, LocalDate> siguiente = pendientes.entrySet().iterator().next();
            pendientes.remove(siguiente.getKey());
            Clave c = siguiente.getKey();
            LocalDate fecha = siguiente.getValue();
            Stock stock = bloqueados.computeIfAbsent(c, this::bloquear);
            Saldo inicial = movimientos.anteriores(c.productoId(), c.almacenId(), fecha, PageRequest.of(0, 1)).stream()
                    .findFirst().map(Movimiento::saldo).orElse(Saldo.CERO);
            Kardex.Resultado r;
            try {
                r = Kardex.recalcular(inicial, movimientos.desde(c.productoId(), c.almacenId(), fecha));
            } catch (StockInsuficienteException e) {
                throw new ReglaNegocioException(describir(c, productos) + ": " + e.getMessage());
            }
            stock.actualizar(r.saldoFinal());
            for (Movimiento salida : r.transferenciasCambiadas()) {
                Movimiento entrada = movimientos.findById(salida.getContraparteId()).orElseThrow();
                entrada.costoDeTransferencia(salida.getCostoUnitario());
                pendientes.merge(new Clave(entrada.getProductoId(), entrada.getAlmacenId()), entrada.getFecha(),
                        (a, b) -> a.isBefore(b) ? a : b);
            }
        }
    }

    /** En un orden fijo, para que dos usuarios no se esperen mutuamente. */
    private Map<Clave, Stock> bloquearEnOrden(Collection<Clave> claves, Map<Clave, Stock> bloqueados) {
        claves.stream().filter(c -> !bloqueados.containsKey(c))
                .sorted(Comparator.comparing(Clave::productoId).thenComparing(Clave::almacenId))
                .forEach(c -> bloqueados.put(c, bloquear(c)));
        return bloqueados;
    }

    private Stock bloquear(Clave c) {
        return stocks.paraActualizar(c.productoId(), c.almacenId())
                .orElseGet(() -> stocks.saveAndFlush(Stock.nuevo(c.productoId(), c.almacenId())));
    }

    private String describir(Clave c, Map<Long, ProductoResumen> productos) {
        ProductoResumen p = productos.get(c.productoId());
        String almacen = almacenes.findById(c.almacenId()).map(Almacen::getCodigo).orElse("?");
        return (p == null ? "Producto " + c.productoId() : p.codigo()) + " en " + almacen;
    }
}
