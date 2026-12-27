package pe.facturacion.ventas.aplicacion;

import pe.facturacion.common.dominio.PagoInmediato;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.dominio.Igv;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.common.seguridad.UsuarioActual;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.aplicacion.NumeracionComprobantes;
import pe.facturacion.empresa.aplicacion.NumeracionComprobantes.SerieActiva;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.ventas.aplicacion.DatosDeVenta.LineaPedida;
import pe.facturacion.ventas.dominio.CabeceraVenta;
import pe.facturacion.ventas.dominio.ClienteComprobante;
import pe.facturacion.ventas.dominio.ComprobanteAnulado;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.dominio.Cotizacion;
import pe.facturacion.ventas.dominio.CuotaNueva;
import pe.facturacion.ventas.dominio.EstadoComprobante;
import pe.facturacion.common.dominio.FormaPago;
import pe.facturacion.ventas.infra.ComprobanteVentaRepository;
import pe.facturacion.ventas.infra.CotizacionRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Facturas y boletas de la empresa activa. Emitir asigna el número con la serie bloqueada y publica
 * {@code ComprobanteEmitido}, que inventario procesa en la misma transacción: si falta stock o el mes
 * está cerrado, no se emite nada ni se gasta el número.
 */
@Service
public class VentaService {

    /** clienteId null: clientes varios (clienteNombre opcional). enviarA: correo para mandar el PDF al emitir. */
    public record NuevaVenta(TipoComprobante tipo, String serie, LocalDate fechaEmision, Long clienteId,
                             String clienteNombre, Moneda moneda, Long almacenId, FormaPago formaPago,
                             List<CuotaNueva> cuotas, String observacion, Long cotizacionId,
                             List<LineaPedida> lineas, String enviarA, PagoInmediato cobro) {}

    /** Lo que el formulario necesita para calcular y validar igual que el servidor. */
    public record Parametros(BigDecimal tasaIgv, BigDecimal umbralBoletaSinDocumento, int diasEmisionAtrasada,
                             LocalDate hoy, List<SerieActiva> series, boolean correoConfigurado,
                             boolean cuentaDetracciones) {}

    /** El comprobante con lo que se muestra junto a él. */
    public record Detalle(ComprobanteVenta comprobante, ComprobanteVenta referencia, List<ComprobanteVenta> notas) {}

    private final ComprobanteVentaRepository comprobantes;
    private final CotizacionRepository cotizaciones;
    private final DatosDeVenta datos;
    private final NumeracionComprobantes numeracion;
    private final ConsultaEmpresas empresas;
    private final CalendarioVentas calendario;
    private final EnvioCorreoService envios;
    private final ContextoUsuario contexto;
    private final PoliticaVentas politica;
    private final ApplicationEventPublisher eventos;
    private final Clock clock;

    public VentaService(ComprobanteVentaRepository comprobantes, CotizacionRepository cotizaciones, DatosDeVenta datos,
                        NumeracionComprobantes numeracion, ConsultaEmpresas empresas, CalendarioVentas calendario,
                        EnvioCorreoService envios, ContextoUsuario contexto, PoliticaVentas politica,
                        ApplicationEventPublisher eventos, Clock clock) {
        this.comprobantes = comprobantes;
        this.cotizaciones = cotizaciones;
        this.datos = datos;
        this.numeracion = numeracion;
        this.empresas = empresas;
        this.calendario = calendario;
        this.envios = envios;
        this.contexto = contexto;
        this.politica = politica;
        this.eventos = eventos;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Parametros parametros() {
        Long empresaId = contexto.empresaId();
        politica.comprobarConsulta(contexto.usuario());
        var emisor = empresas.emisor(empresaId);
        return new Parametros(Igv.TASA, ComprobanteVenta.UMBRAL_BOLETA_SIN_DOCUMENTO, emisor.diasEmisionAtrasada(),
                calendario.hoy(), numeracion.activas(), envios.configurado(), emisor.cuentaDetracciones() != null);
    }

    @Transactional(readOnly = true)
    public Page<ComprobanteVenta> listar(String q, TipoComprobante tipo, Boolean notas, EstadoComprobante estado,
                                         LocalDate desde, LocalDate hasta, Pageable pageable) {
        consultar();
        return comprobantes.buscar(Textos.patronBusqueda(q), tipo, notas, estado, desde, hasta, pageable);
    }

    @Transactional(readOnly = true)
    public Detalle obtener(Long id) {
        consultar();
        ComprobanteVenta v = buscar(id);
        v.getLineas();
        v.getCuotas();
        ComprobanteVenta ref = v.getReferenciaId() == null ? null : buscar(v.getReferenciaId());
        return new Detalle(v, ref, v.esNota() ? List.of() : comprobantes.findByReferenciaIdOrderById(v.getId()));
    }

    @Transactional
    public ComprobanteVenta emitir(NuevaVenta n) {
        Long empresaId = contexto.empresaId();
        politica.comprobarEmision(contexto.usuario());
        var emisor = empresas.emisor(empresaId);
        calendario.comprobarEmision(n.fechaEmision(), emisor.diasEmisionAtrasada());
        if (n.tipo() == null) throw new ReglaNegocioException("Indica si es factura o boleta");
        ClienteComprobante cliente = datos.cliente(n.clienteId(), n.clienteNombre());
        Moneda moneda = n.moneda() == null ? Moneda.SOLES : n.moneda();
        BigDecimal tc = datos.tipoCambio(moneda, n.fechaEmision());
        var lineas = datos.lineas(n.lineas(), tc);
        Cotizacion cotizacion = n.cotizacionId() == null ? null
                : cotizaciones.findById(n.cotizacionId()).orElseThrow(() -> new NoEncontradoException("Cotización"));
        int numero = numeracion.siguiente(n.tipo(), n.serie());
        CabeceraVenta cabecera = new CabeceraVenta(n.tipo(), n.serie().trim().toUpperCase(), numero, n.fechaEmision(),
                cliente, moneda, tc, n.almacenId(), n.formaPago(), n.cotizacionId(), n.observacion());
        ComprobanteVenta v = comprobantes.save(ComprobanteVenta.emitir(cabecera, lineas, n.cuotas(), emisor.cuentaDetracciones()));
        if (cotizacion != null) cotizacion.facturar(v.getId(), calendario.hoy());
        eventos.publishEvent(v.eventoEmision());
        eventos.publishEvent(v.eventoPorCobrar(n.cobro()));
        if (n.enviarA() != null && !n.enviarA().isBlank()) envios.programar(v, n.enviarA());
        return v;
    }

    /** Anulación interna, con motivo y auditoría. Un comprobante con notas vigentes no se anula. */
    @Transactional
    public ComprobanteVenta anular(Long id, Long version, String motivo) {
        contexto.empresaId();
        UsuarioActual u = contexto.usuario();
        politica.comprobarNotasYAnulacion(u);
        ComprobanteVenta v = buscar(id);
        v.comprobarVersion(version);
        if (!v.esNota() && comprobantes.existsByReferenciaIdAndEstado(v.getId(), EstadoComprobante.EMITIDO)) {
            throw new ReglaNegocioException(v.referencia() + " tiene notas vigentes: anúlalas primero");
        }
        v.anular(motivo, u.id(), LocalDateTime.now(clock));
        eventos.publishEvent(new ComprobanteAnulado(v.getId()));
        v.getLineas(); // dentro de la transacción, para la respuesta
        v.getCuotas();
        return v;
    }

    private void consultar() {
        contexto.empresaId();
        politica.comprobarConsulta(contexto.usuario());
    }

    private ComprobanteVenta buscar(Long id) {
        return comprobantes.findById(id).orElseThrow(() -> new NoEncontradoException("Comprobante"));
    }
}
