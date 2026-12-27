package pe.facturacion.ventas.aplicacion;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.aplicacion.NumeracionComprobantes;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.dominio.Concepto;
import pe.facturacion.ventas.dominio.EstadoComprobante;
import pe.facturacion.ventas.dominio.LineaNueva;
import pe.facturacion.ventas.dominio.LineaVenta;
import pe.facturacion.ventas.dominio.MotivoNotaCredito;
import pe.facturacion.ventas.dominio.MotivoNotaDebito;
import pe.facturacion.ventas.dominio.SaldoNotas;
import pe.facturacion.ventas.infra.ComprobanteVentaRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Notas de crédito y de débito sobre una factura o boleta emitida. Una nota de crédito que devuelve
 * mercadería publica {@code NotaCreditoEmitida}, e inventario la reingresa en la misma transacción.
 */
@Service
public class NotaService {

    /**
     * Línea de una nota: sobre una línea del comprobante (lineaOrigen) o un concepto libre (descripción y
     * afectación). En una devolución el precio es el del comprobante y se ignora el que venga.
     */
    public record LineaNota(Integer lineaOrigen, String descripcion, AfectacionIgv afectacion, BigDecimal cantidad,
                            BigDecimal precioUnitario) {}

    public record NuevaNota(Long comprobanteId, TipoComprobante tipo, String serie, LocalDate fechaEmision,
                            MotivoNotaCredito motivoCredito, MotivoNotaDebito motivoDebito, String sustento,
                            List<LineaNota> lineas, String enviarA) {}

    /** Lo que el formulario muestra antes de emitir: el saldo de cada línea y del total. */
    public record Disponible(ComprobanteVenta comprobante, SaldoNotas saldo) {}

    private final ComprobanteVentaRepository comprobantes;
    private final NumeracionComprobantes numeracion;
    private final ConsultaEmpresas empresas;
    private final CalendarioVentas calendario;
    private final EnvioCorreoService envios;
    private final ContextoUsuario contexto;
    private final PoliticaVentas politica;
    private final ApplicationEventPublisher eventos;

    public NotaService(ComprobanteVentaRepository comprobantes, NumeracionComprobantes numeracion,
                       ConsultaEmpresas empresas, CalendarioVentas calendario, EnvioCorreoService envios,
                       ContextoUsuario contexto, PoliticaVentas politica, ApplicationEventPublisher eventos) {
        this.comprobantes = comprobantes;
        this.numeracion = numeracion;
        this.empresas = empresas;
        this.calendario = calendario;
        this.envios = envios;
        this.contexto = contexto;
        this.politica = politica;
        this.eventos = eventos;
    }

    @Transactional(readOnly = true)
    public Disponible disponible(Long comprobanteId) {
        contexto.empresaId();
        politica.comprobarNotasYAnulacion(contexto.usuario());
        ComprobanteVenta v = buscar(comprobanteId);
        v.getLineas();
        return new Disponible(v, saldo(v));
    }

    @Transactional
    public ComprobanteVenta emitir(NuevaNota n) {
        Long empresaId = contexto.empresaId();
        politica.comprobarNotasYAnulacion(contexto.usuario());
        if (n.tipo() != TipoComprobante.NOTA_CREDITO && n.tipo() != TipoComprobante.NOTA_DEBITO) {
            throw new ReglaNegocioException("Indica si es nota de crédito o de débito");
        }
        if (n.comprobanteId() == null) throw new ReglaNegocioException("Indica el comprobante que modifica la nota");
        calendario.comprobarEmision(n.fechaEmision(), empresas.emisor(empresaId).diasEmisionAtrasada());
        ComprobanteVenta origen = buscar(n.comprobanteId());
        List<LineaNueva> pedidas = n.lineas() == null ? List.of() : n.lineas().stream()
                .map(l -> new LineaNueva(l.lineaOrigen() != null ? null : Concepto.libre(l.descripcion(), l.afectacion()),
                        l.cantidad(), l.precioUnitario(), l.lineaOrigen()))
                .toList();
        int numero = numeracion.siguiente(n.tipo(), n.serie());
        ComprobanteVenta nota;
        if (n.tipo() == TipoComprobante.NOTA_CREDITO) {
            nota = comprobantes.save(ComprobanteVenta.notaCredito(origen, saldo(origen), n.motivoCredito(), n.sustento(),
                    n.serie(), numero, n.fechaEmision(), pedidas));
            eventos.publishEvent(nota.eventoDevolucion());
            eventos.publishEvent(nota.eventoCredito());
        } else {
            nota = comprobantes.save(ComprobanteVenta.notaDebito(origen, n.motivoDebito(), n.sustento(), n.serie(), numero,
                    n.fechaEmision(), pedidas));
            eventos.publishEvent(nota.eventoPorCobrar(null));
        }
        if (n.enviarA() != null && !n.enviarA().isBlank()) envios.programar(nota, n.enviarA());
        return nota;
    }

    /** Suma de las notas de crédito vigentes: importe acreditado y cantidades devueltas por línea. */
    private SaldoNotas saldo(ComprobanteVenta origen) {
        List<ComprobanteVenta> notas = comprobantes.findByReferenciaIdAndTipoAndEstado(origen.getId(),
                TipoComprobante.NOTA_CREDITO, EstadoComprobante.EMITIDO);
        BigDecimal acreditado = BigDecimal.ZERO;
        Map<Integer, BigDecimal> devuelto = new HashMap<>();
        for (ComprobanteVenta nc : notas) {
            acreditado = acreditado.add(nc.getTotales().getTotal());
            if (!nc.getMotivoCredito().devuelveStock()) continue;
            for (LineaVenta l : nc.getLineas()) {
                if (l.getLineaOrigen() != null) devuelto.merge(l.getLineaOrigen(), l.getDetalle().getCantidad(), BigDecimal::add);
            }
        }
        return new SaldoNotas(devuelto, acreditado);
    }

    private ComprobanteVenta buscar(Long id) {
        return comprobantes.findById(id).orElseThrow(() -> new NoEncontradoException("Comprobante"));
    }
}
