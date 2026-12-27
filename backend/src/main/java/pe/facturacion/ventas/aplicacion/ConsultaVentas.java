package pe.facturacion.ventas.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.infra.ComprobanteVentaRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lecturas de ventas para los informes y el resumen del día. Cada módulo que la usa comprueba sus propios
 * permisos (Contabilidad, para los registros): aquí solo se exige una empresa activa.
 */
@Service
public class ConsultaVentas {

    /** Comprobantes de un período, con los que modifican sus notas (aunque sean de otro período). */
    public record Periodo(List<ComprobanteVenta> comprobantes, Map<Long, ComprobanteVenta> referencias) {}

    /** Ventas emitidas en una moneda: facturas, boletas y notas de débito menos notas de crédito. */
    public record Total(Moneda moneda, BigDecimal monto, long comprobantes) {}

    private final ComprobanteVentaRepository comprobantes;
    private final ContextoUsuario contexto;

    public ConsultaVentas(ComprobanteVentaRepository comprobantes, ContextoUsuario contexto) {
        this.comprobantes = comprobantes;
        this.contexto = contexto;
    }

    /** Emitidos y anulados, por fecha, tipo, serie y número. */
    @Transactional(readOnly = true)
    public Periodo delPeriodo(LocalDate desde, LocalDate hasta) {
        contexto.empresaId();
        List<ComprobanteVenta> lista = comprobantes.delPeriodo(desde, hasta);
        lista.forEach(ComprobanteVenta::getCuotas);
        List<Long> ids = lista.stream().map(ComprobanteVenta::getReferenciaId).filter(java.util.Objects::nonNull).distinct().toList();
        Map<Long, ComprobanteVenta> refs = ids.isEmpty() ? Map.of()
                : comprobantes.findAllById(ids).stream().collect(Collectors.toMap(ComprobanteVenta::getId, Function.identity()));
        return new Periodo(lista, refs);
    }

    @Transactional(readOnly = true)
    public List<Total> totales(LocalDate desde, LocalDate hasta) {
        contexto.empresaId();
        Map<Moneda, Total> r = new LinkedHashMap<>();
        for (Object[] f : comprobantes.totalesPorTipo(desde, hasta)) {
            Moneda m = (Moneda) f[0];
            TipoComprobante t = (TipoComprobante) f[1];
            BigDecimal monto = (BigDecimal) f[2];
            long n = (Long) f[3];
            boolean credito = t == TipoComprobante.NOTA_CREDITO;
            boolean cuenta = t == TipoComprobante.FACTURA || t == TipoComprobante.BOLETA;
            Total nuevo = new Total(m, credito ? monto.negate() : monto, cuenta ? n : 0);
            r.merge(m, nuevo, (a, b) -> new Total(m, a.monto().add(b.monto()), a.comprobantes() + b.comprobantes()));
        }
        return List.copyOf(r.values());
    }
}
