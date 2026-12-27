package pe.facturacion.ventas.web;

import pe.facturacion.common.dominio.MedioPago;
import pe.facturacion.common.dominio.PagoInmediato;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.common.dominio.CodigoSunat;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.ventas.aplicacion.CotizacionService;
import pe.facturacion.ventas.aplicacion.DatosDeVenta.LineaPedida;
import pe.facturacion.ventas.aplicacion.NotaService;
import pe.facturacion.ventas.aplicacion.VentaService;
import pe.facturacion.ventas.dominio.ClienteComprobante;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.dominio.Cotizacion;
import pe.facturacion.ventas.dominio.CuotaNueva;
import pe.facturacion.ventas.dominio.DetalleLinea;
import pe.facturacion.ventas.dominio.EnvioCorreo;
import pe.facturacion.common.dominio.FormaPago;
import pe.facturacion.ventas.dominio.MotivoNotaCredito;
import pe.facturacion.ventas.dominio.MotivoNotaDebito;
import pe.facturacion.ventas.dominio.SaldoNotas;
import pe.facturacion.ventas.dominio.Totales;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Entrada y salida de la API de ventas: nunca se exponen las entidades. */
public final class VentaDtos {

    private VentaDtos() {}

    // --- Entrada ---------------------------------------------------------------------------

    public record LineaRequest(
            @NotNull(message = "Elige el producto") Long productoId,
            @NotNull(message = "Indica la cantidad") @DecimalMin(value = "0.0001", message = "Mayor que cero")
            @Digits(integer = 10, fraction = 4, message = "Hasta 4 decimales") BigDecimal cantidad,
            @DecimalMin(value = "0.0000000001", message = "Mayor que cero")
            @Digits(integer = 10, fraction = 10, message = "Precio fuera de rango") BigDecimal precioUnitario) {

        LineaPedida pedida() {
            return new LineaPedida(productoId, cantidad, precioUnitario);
        }
    }

    public record CuotaRequest(
            @NotNull(message = "Indica el monto") @Digits(integer = 12, fraction = 2, message = "Hasta 2 decimales") BigDecimal monto,
            @NotNull(message = "Indica el vencimiento") LocalDate fechaVencimiento) {}

    public record VentaRequest(
            @NotBlank(message = "Indica si es factura o boleta") String tipoComprobante,
            @NotBlank(message = "Elige la serie") String serie,
            @NotNull(message = "Indica la fecha de emisión") LocalDate fechaEmision,
            Long clienteId,
            @Size(max = 200) String clienteNombre,
            String moneda,
            Long almacenId,
            String formaPago,
            List<@Valid CuotaRequest> cuotas,
            @Size(max = 300) String observacion,
            Long cotizacionId,
            @NotNull(message = "Agrega al menos un producto") List<@Valid LineaRequest> lineas,
            @Size(max = 150) String enviarA,
            /** Código del catálogo 59 si se cobró al emitirla; vacío si queda pendiente. */
            String cobroMedio,
            @Size(max = 40) String cobroNumeroOperacion) {

        VentaService.NuevaVenta nueva() {
            return new VentaService.NuevaVenta(CodigoSunat.deCodigo(TipoComprobante.class, tipoComprobante), serie,
                    fechaEmision, clienteId, clienteNombre, monedaDe(moneda),
                    almacenId, formaPagoDe(formaPago),
                    cuotas == null ? List.of() : cuotas.stream().map(c -> new CuotaNueva(c.monto(), c.fechaVencimiento())).toList(),
                    observacion, cotizacionId, lineas.stream().map(LineaRequest::pedida).toList(), enviarA,
                    cobroMedio == null || cobroMedio.isBlank() ? null
                            : new PagoInmediato(CodigoSunat.deCodigo(MedioPago.class, cobroMedio), cobroNumeroOperacion));
        }
    }

    public record LineaNotaRequest(
            Integer lineaOrigen,
            @Size(max = 250) String descripcion,
            String afectacion,
            @NotNull(message = "Indica la cantidad") @Digits(integer = 10, fraction = 4, message = "Hasta 4 decimales") BigDecimal cantidad,
            @Digits(integer = 10, fraction = 10, message = "Precio fuera de rango") BigDecimal precioUnitario) {}

    public record NotaRequest(
            @NotNull(message = "Indica el comprobante") Long comprobanteId,
            @NotBlank(message = "Indica si es nota de crédito o de débito") String tipoComprobante,
            @NotBlank(message = "Elige la serie") String serie,
            @NotNull(message = "Indica la fecha de emisión") LocalDate fechaEmision,
            @NotBlank(message = "Indica el motivo") String motivo,
            @NotBlank(message = "Explica el sustento") @Size(max = 250) String sustento,
            List<@Valid LineaNotaRequest> lineas,
            @Size(max = 150) String enviarA) {

        NotaService.NuevaNota nueva() {
            TipoComprobante tipo = CodigoSunat.deCodigo(TipoComprobante.class, tipoComprobante);
            boolean credito = tipo == TipoComprobante.NOTA_CREDITO;
            return new NotaService.NuevaNota(comprobanteId, tipo, serie, fechaEmision,
                    credito ? CodigoSunat.deCodigo(MotivoNotaCredito.class, motivo) : null,
                    credito ? null : CodigoSunat.deCodigo(MotivoNotaDebito.class, motivo), sustento,
                    lineas == null ? List.of() : lineas.stream().map(l -> new NotaService.LineaNota(l.lineaOrigen(),
                            l.descripcion(), l.afectacion() == null || l.afectacion().isBlank() ? null
                            : CodigoSunat.deCodigo(AfectacionIgv.class, l.afectacion()), l.cantidad(), l.precioUnitario())).toList(),
                    enviarA);
        }
    }

    public record CotizacionRequest(
            LocalDate fecha,
            LocalDate validaHasta,
            Long clienteId,
            @Size(max = 200) String clienteNombre,
            String moneda,
            @Size(max = 300) String observacion,
            @NotNull(message = "Agrega al menos un producto") List<@Valid LineaRequest> lineas) {

        CotizacionService.NuevaCotizacion nueva() {
            return new CotizacionService.NuevaCotizacion(fecha, validaHasta, clienteId, clienteNombre, monedaDe(moneda),
                    observacion, lineas.stream().map(LineaRequest::pedida).toList());
        }
    }

    public record AnulacionRequest(@NotBlank(message = "Indica el motivo") @Size(max = 300) String motivo, Long version) {}

    public record VersionRequest(Long version) {}

    public record EnvioRequest(@NotBlank(message = "Indica el correo") @Size(max = 150) String destinatario) {}

    static FormaPago formaPagoDe(String valor) {
        if (valor == null || valor.isBlank()) return FormaPago.CONTADO;
        try {
            return FormaPago.valueOf(valor);
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException("La forma de pago es CONTADO o CREDITO");
        }
    }

    static Moneda monedaDe(String codigo) {
        return codigo == null || codigo.isBlank() ? Moneda.SOLES : CodigoSunat.deCodigo(Moneda.class, codigo);
    }

    // --- Salida ----------------------------------------------------------------------------

    public record Opcion(String codigo, String descripcion) {}

    public record MotivoDto(String codigo, String descripcion, String alcance, boolean devuelveStock) {}

    public record SerieDto(String tipoComprobante, String serie, long siguiente) {}

    public record ParametrosDto(BigDecimal tasaIgv, BigDecimal umbralBoletaSinDocumento, int diasEmisionAtrasada,
                                LocalDate hoy, List<SerieDto> series, boolean correoConfigurado,
                                boolean cuentaDetracciones, List<Opcion> monedas, List<Opcion> afectaciones,
                                List<MotivoDto> motivosCredito, List<Opcion> motivosDebito,
                                List<DetraccionTasaDto> detracciones, List<Opcion> mediosPago) {}

    /** Catálogo 54 con su porcentaje y umbral en soles, para la vista previa del formulario. */
    public record DetraccionTasaDto(String codigo, String descripcion, BigDecimal porcentaje, BigDecimal umbral) {}

    public record ClienteDto(Long id, String tipoDocumento, String tipoDocumentoDescripcion, String documento,
                             String nombre, String direccion, String email) {
        static ClienteDto of(ClienteComprobante c) {
            return new ClienteDto(c.getClienteId(), c.getTipoDocumento() == null ? null : c.getTipoDocumento().codigo(),
                    c.getTipoDocumento() == null ? null : c.getTipoDocumento().descripcion(), c.getDocumento(),
                    c.getNombre(), c.getDireccion(), c.getEmail());
        }
    }

    public record TotalesDto(BigDecimal opGravadas, BigDecimal opExoneradas, BigDecimal opInafectas,
                             BigDecimal opExportacion, BigDecimal igv, BigDecimal total) {
        static TotalesDto of(Totales t) {
            return new TotalesDto(t.getOpGravadas(), t.getOpExoneradas(), t.getOpInafectas(), t.getOpExportacion(),
                    t.getIgv(), t.getTotal());
        }
    }

    public record LineaDto(int numero, Integer lineaOrigen, Long productoId, String codigo, String descripcion,
                           String unidad, String afectacion, BigDecimal cantidad, BigDecimal precioUnitario,
                           BigDecimal valorUnitario, BigDecimal valorVenta, BigDecimal igv, BigDecimal importe) {
        static LineaDto of(int numero, Integer lineaOrigen, DetalleLinea d) {
            return new LineaDto(numero, lineaOrigen, d.getProductoId(), d.getCodigo(), d.getDescripcion(), d.getUnidad(),
                    d.getAfectacion().codigo(), d.getCantidad(), d.getPrecioUnitario(), d.getValorUnitario(),
                    d.getValorVenta(), d.getIgv(), d.getImporte());
        }
    }

    public record CuotaDto(int numero, BigDecimal monto, LocalDate fechaVencimiento) {}

    public record DetraccionDto(String codigo, String descripcion, BigDecimal porcentaje, BigDecimal monto, String cuenta) {}

    /** Un comprobante en una lista, o como referencia de otro. */
    public record ComprobanteFila(Long id, String tipoComprobante, String tipoDescripcion, String serie, int numero,
                                  String referencia, LocalDate fechaEmision, String clienteDocumento,
                                  String clienteNombre, String moneda, BigDecimal total, BigDecimal montoNeto,
                                  String estado, boolean esNota, Long referenciaId, String motivo) {
        static ComprobanteFila of(ComprobanteVenta c) {
            return new ComprobanteFila(c.getId(), c.getTipo().codigo(), c.getTipo().descripcion(), c.getSerie(),
                    c.getNumero(), c.referencia(), c.getFechaEmision(), c.getCliente().getDocumento(),
                    c.getCliente().getNombre(), c.getMoneda().codigo(), c.getTotales().getTotal(), c.getMontoNeto(),
                    c.getEstado().name(), c.esNota(), c.getReferenciaId(), motivoDe(c));
        }
    }

    public record ComprobanteDto(Long id, String tipoComprobante, String tipoDescripcion, String serie, int numero,
                                 String referencia, LocalDate fechaEmision, ClienteDto cliente, String moneda,
                                 BigDecimal tipoCambio, Long almacenId, String formaPago, TotalesDto totales,
                                 DetraccionDto detraccion, BigDecimal montoNeto, List<LineaDto> lineas,
                                 List<CuotaDto> cuotas, ComprobanteFila documentoModificado, String motivo,
                                 String sustento, List<ComprobanteFila> notas, Long cotizacionId, String observacion,
                                 String estado, String motivoAnulacion, LocalDateTime anuladoEn,
                                 LocalDateTime creadoEn, long version) {

        static ComprobanteDto of(ComprobanteVenta c) {
            return of(new VentaService.Detalle(c, null, List.of()));
        }

        static ComprobanteDto of(VentaService.Detalle detalle) {
            ComprobanteVenta c = detalle.comprobante();
            var d = c.getDetraccion();
            return new ComprobanteDto(c.getId(), c.getTipo().codigo(), c.getTipo().descripcion(), c.getSerie(),
                    c.getNumero(), c.referencia(), c.getFechaEmision(), ClienteDto.of(c.getCliente()),
                    c.getMoneda().codigo(), c.getTipoCambio(), c.getAlmacenId(), c.getFormaPago().name(),
                    TotalesDto.of(c.getTotales()),
                    d == null ? null : new DetraccionDto(d.getCodigo().codigo(), d.getCodigo().descripcion(),
                            d.getPorcentaje(), d.getMonto(), d.getCuenta()),
                    c.getMontoNeto(),
                    c.getLineas().stream().map(l -> LineaDto.of(l.getNumero(), l.getLineaOrigen(), l.getDetalle())).toList(),
                    c.getCuotas().stream().map(q -> new CuotaDto(q.getNumero(), q.getMonto(), q.getFechaVencimiento())).toList(),
                    detalle.referencia() == null ? null : ComprobanteFila.of(detalle.referencia()), motivoDe(c),
                    c.getSustento(), detalle.notas().stream().map(ComprobanteFila::of).toList(), c.getCotizacionId(),
                    c.getObservacion(), c.getEstado().name(), c.getMotivoAnulacion(), c.getAnuladoEn(), c.getCreadoEn(),
                    c.getVersion());
        }
    }

    static String motivoDe(ComprobanteVenta c) {
        if (c.getMotivoCredito() != null) return c.getMotivoCredito().codigo() + " · " + c.getMotivoCredito().descripcion();
        if (c.getMotivoDebito() != null) return c.getMotivoDebito().codigo() + " · " + c.getMotivoDebito().descripcion();
        return null;
    }

    /** Lo que queda de cada línea y del total para una nota de crédito. */
    public record DisponibleDto(ComprobanteFila comprobante, BigDecimal total, BigDecimal acreditado,
                                BigDecimal porAcreditar, List<LineaDisponible> lineas) {

        public record LineaDisponible(int numero, String codigo, String descripcion, String unidad, String afectacion,
                                      BigDecimal cantidad, BigDecimal devuelto, BigDecimal porDevolver,
                                      BigDecimal precioUnitario, boolean controlaStock) {}

        static DisponibleDto of(NotaService.Disponible d) {
            ComprobanteVenta c = d.comprobante();
            SaldoNotas s = d.saldo();
            return new DisponibleDto(ComprobanteFila.of(c), c.getTotales().getTotal(), s.acreditado(),
                    c.getTotales().getTotal().subtract(s.acreditado()),
                    c.getLineas().stream().map(l -> {
                        DetalleLinea x = l.getDetalle();
                        BigDecimal devuelto = s.devuelto(l.getNumero());
                        return new LineaDisponible(l.getNumero(), x.getCodigo(), x.getDescripcion(), x.getUnidad(),
                                x.getAfectacion().codigo(), x.getCantidad(), devuelto, x.getCantidad().subtract(devuelto),
                                x.getPrecioUnitario(), x.isControlaStock());
                    }).toList());
        }
    }

    public record EnvioDto(Long id, String destinatario, String estado, int intentos, String ultimoError,
                           LocalDateTime enviadoEn, LocalDateTime creadoEn) {
        static EnvioDto of(EnvioCorreo e) {
            return new EnvioDto(e.getId(), e.getDestinatario(), e.getEstado().name(), e.getIntentos(), e.getUltimoError(),
                    e.getEnviadoEn(), e.getCreadoEn());
        }
    }

    public record CotizacionFila(Long id, String referencia, LocalDate fecha, LocalDate validaHasta,
                                 String clienteDocumento, String clienteNombre, String moneda, BigDecimal total,
                                 String estado, Long comprobanteId) {
        static CotizacionFila of(Cotizacion c, LocalDate hoy) {
            return new CotizacionFila(c.getId(), c.referencia(), c.getFecha(), c.getValidaHasta(),
                    c.getCliente().getDocumento(), c.getCliente().getNombre(), c.getMoneda().codigo(),
                    c.getTotales().getTotal(), c.vencida(hoy) ? "VENCIDA" : c.getEstado().name(), c.getComprobanteId());
        }
    }

    public record CotizacionDto(Long id, String referencia, LocalDate fecha, LocalDate validaHasta, ClienteDto cliente,
                                String moneda, TotalesDto totales, List<LineaDto> lineas, String observacion,
                                String estado, Long comprobanteId, LocalDateTime creadoEn, long version) {
        static CotizacionDto of(Cotizacion c, LocalDate hoy) {
            return new CotizacionDto(c.getId(), c.referencia(), c.getFecha(), c.getValidaHasta(), ClienteDto.of(c.getCliente()),
                    c.getMoneda().codigo(), TotalesDto.of(c.getTotales()),
                    c.getLineas().stream().map(l -> LineaDto.of(l.getNumero(), null, l.getDetalle())).toList(),
                    c.getObservacion(), c.vencida(hoy) ? "VENCIDA" : c.getEstado().name(), c.getComprobanteId(),
                    c.getCreadoEn(), c.getVersion());
        }
    }
}
