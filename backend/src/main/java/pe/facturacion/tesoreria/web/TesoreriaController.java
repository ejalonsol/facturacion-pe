package pe.facturacion.tesoreria.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.facturacion.common.dominio.CodigoSunat;
import pe.facturacion.common.dominio.MedioPago;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.PagoInmediato;
import pe.facturacion.common.web.PageResponse;
import pe.facturacion.tesoreria.aplicacion.CarteraService;
import pe.facturacion.tesoreria.aplicacion.OperacionService;
import pe.facturacion.tesoreria.dominio.Abono;
import pe.facturacion.tesoreria.dominio.AntiguedadSaldos;
import pe.facturacion.tesoreria.dominio.AplicacionOperacion;
import pe.facturacion.tesoreria.dominio.Cuenta;
import pe.facturacion.tesoreria.dominio.EstadoOperacion;
import pe.facturacion.tesoreria.dominio.OperacionTesoreria;
import pe.facturacion.tesoreria.dominio.TipoCuenta;
import pe.facturacion.tesoreria.dominio.TipoOperacion;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;

/** Cuentas por cobrar y por pagar, cobros, pagos y antigüedad de saldos. */
@RestController
@RequestMapping("/api/tesoreria")
public class TesoreriaController {

    public record Opcion(String codigo, String descripcion) {}

    public record ParametrosDto(LocalDate hoy, List<Opcion> mediosPago) {}

    public record CuentaFila(Long id, String tipo, String tipoComprobante, String referencia, String terceroDocumento,
                             String terceroNombre, String moneda, LocalDate fechaEmision, LocalDate vencimiento,
                             long diasVencido, BigDecimal importe, BigDecimal abonado, BigDecimal saldo, String estado) {
        static CuentaFila of(Cuenta c, LocalDate hoy) {
            LocalDate v = c.proximoVencimiento();
            long dias = c.pendiente() ? Math.max(0, ChronoUnit.DAYS.between(v, hoy)) : 0;
            return new CuentaFila(c.getId(), c.getTipo().name(), c.getTipoComprobante(), c.getReferencia(),
                    c.getTerceroDocumento(), c.getTerceroNombre(), c.getMoneda().codigo(), c.getFechaEmision(), v, dias,
                    c.getImporte(), c.getAbonado(), c.saldo(), c.getEstado().name());
        }
    }

    public record VencimientoDto(int numero, LocalDate fecha, BigDecimal monto, BigDecimal pendiente) {}

    public record AbonoDto(String tipo, Long origenId, LocalDate fecha, BigDecimal monto) {
        static AbonoDto of(Abono a) {
            return new AbonoDto(a.getTipo().name(), a.getOrigenId(), a.getFecha(), a.getMonto());
        }
    }

    public record CuentaDto(CuentaFila cuenta, List<VencimientoDto> vencimientos, List<AbonoDto> abonos,
                            List<OperacionFila> operaciones) {}

    public record OperacionFila(Long id, String tipo, LocalDate fecha, String terceroDocumento, String terceroNombre,
                                String moneda, String medio, String medioDescripcion, String numeroOperacion,
                                BigDecimal total, String estado, boolean inmediata, String comprobantes) {
        static OperacionFila of(OperacionTesoreria o) {
            List<AplicacionOperacion> a = o.getAplicaciones();
            String refs = a.size() <= 3 ? String.join(", ", a.stream().map(AplicacionOperacion::getReferencia).toList())
                    : a.get(0).getReferencia() + " y " + (a.size() - 1) + " más";
            return new OperacionFila(o.getId(), o.getTipo().name(), o.getFecha(), o.getTerceroDocumento(),
                    o.getTerceroNombre(), o.getMoneda().codigo(), o.getMedio().codigo(), o.getMedio().descripcion(),
                    o.getNumeroOperacion(), o.getTotal(), o.getEstado().name(), o.isInmediata(), refs);
        }
    }

    public record AplicacionDto(int numero, Long cuentaId, String referencia, BigDecimal monto) {}

    public record OperacionDto(OperacionFila operacion, String observacion, String motivoAnulacion,
                               List<AplicacionDto> aplicaciones, LocalDateTime creadoEn, long version) {
        static OperacionDto of(OperacionTesoreria o) {
            return new OperacionDto(OperacionFila.of(o), o.getObservacion(), o.getMotivoAnulacion(),
                    o.getAplicaciones().stream()
                            .map(a -> new AplicacionDto(a.getNumero(), a.getCuentaId(), a.getReferencia(), a.getMonto()))
                            .toList(),
                    o.getCreadoEn(), o.getVersion());
        }
    }

    public record AplicacionRequest(
            @NotNull(message = "Elige el comprobante") Long cuentaId,
            @NotNull(message = "Indica el monto") @DecimalMin(value = "0.01", message = "Mayor que cero")
            @Digits(integer = 12, fraction = 2, message = "Hasta 2 decimales") BigDecimal monto) {}

    public record OperacionRequest(
            @NotBlank(message = "Indica si es un cobro o un pago") String tipo,
            @NotNull(message = "Indica la fecha") LocalDate fecha,
            @NotBlank(message = "Indica el medio de pago") String medio,
            @Size(max = 40) String numeroOperacion,
            @Size(max = 300) String observacion,
            @NotEmpty(message = "Elige al menos un comprobante") List<@Valid AplicacionRequest> aplicaciones) {

        OperacionService.NuevaOperacion nueva() {
            return new OperacionService.NuevaOperacion(tipoOperacion(tipo), fecha,
                    new PagoInmediato(CodigoSunat.deCodigo(MedioPago.class, medio), numeroOperacion), observacion,
                    aplicaciones.stream().map(a -> new OperacionService.Aplicacion(a.cuentaId(), a.monto())).toList());
        }
    }

    public record AnulacionRequest(@NotBlank(message = "Indica el motivo") @Size(max = 300) String motivo, Long version) {}

    public record TramosDto(BigDecimal porVencer, BigDecimal d1a30, BigDecimal d31a60, BigDecimal d61a90,
                            BigDecimal mas90, BigDecimal vencido, BigDecimal total) {
        static TramosDto of(AntiguedadSaldos.Tramos t) {
            return new TramosDto(t.porVencer(), t.d1a30(), t.d31a60(), t.d61a90(), t.mas90(), t.vencido(), t.total());
        }
    }

    public record AntiguedadFila(String documento, String nombre, String moneda, int comprobantes,
                                 long diasMaximoVencido, TramosDto tramos) {}

    public record TotalMoneda(String moneda, TramosDto tramos) {}

    public record AntiguedadDto(LocalDate corte, List<AntiguedadFila> filas, List<TotalMoneda> totales) {}

    private final CarteraService cuentas;
    private final OperacionService operaciones;
    private final Clock clock;

    public TesoreriaController(CarteraService cuentas, OperacionService operaciones, Clock clock) {
        this.cuentas = cuentas;
        this.operaciones = operaciones;
        this.clock = clock;
    }

    @GetMapping("/parametros")
    public ParametrosDto parametros() {
        return new ParametrosDto(LocalDate.now(clock),
                Arrays.stream(MedioPago.values()).map(m -> new Opcion(m.codigo(), m.descripcion())).toList());
    }

    @GetMapping("/cuentas")
    public PageResponse<CuentaFila> cuentas(@RequestParam TipoCuenta tipo,
                                            @RequestParam(required = false) String q,
                                            @RequestParam(required = false) String documento,
                                            @RequestParam(required = false) String moneda,
                                            @RequestParam(defaultValue = "true") boolean pendientes,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        LocalDate hoy = LocalDate.now(clock);
        Moneda m = moneda == null || moneda.isBlank() ? null : CodigoSunat.deCodigo(Moneda.class, moneda);
        return PageResponse.of(cuentas.listar(tipo, q, documento, m, pendientes,
                PageResponse.pedido(page, size, Sort.unsorted())), c -> CuentaFila.of(c, hoy));
    }

    @GetMapping("/cuentas/{id}")
    public CuentaDto cuenta(@PathVariable Long id) {
        CarteraService.Detalle d = cuentas.obtener(id);
        Cuenta c = d.cuenta();
        return new CuentaDto(CuentaFila.of(c, LocalDate.now(clock)),
                c.pendientes().stream().map(p -> new VencimientoDto(p.numero(), p.fecha(), p.monto(), p.pendiente())).toList(),
                c.getAbonos().stream().map(AbonoDto::of).toList(),
                d.operaciones().stream().map(OperacionFila::of).toList());
    }

    @GetMapping("/antiguedad")
    public AntiguedadDto antiguedad(@RequestParam TipoCuenta tipo,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate corte) {
        AntiguedadSaldos.Resultado r = cuentas.antiguedad(tipo, corte);
        return new AntiguedadDto(r.corte(),
                r.filas().stream().map(f -> new AntiguedadFila(f.documento(), f.nombre(), f.moneda().codigo(),
                        f.comprobantes(), f.diasMaximoVencido(), TramosDto.of(f.tramos()))).toList(),
                r.totales().entrySet().stream().map(e -> new TotalMoneda(e.getKey().codigo(), TramosDto.of(e.getValue()))).toList());
    }

    @GetMapping("/operaciones")
    public PageResponse<OperacionFila> operaciones(@RequestParam String tipo,
                                                   @RequestParam(required = false) String q,
                                                   @RequestParam(required = false) EstadoOperacion estado,
                                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(operaciones.listar(tipoOperacion(tipo), q, estado, desde, hasta,
                PageResponse.pedido(page, size, Sort.unsorted())), OperacionFila::of);
    }

    @GetMapping("/operaciones/{id}")
    public OperacionDto operacion(@PathVariable Long id) {
        return OperacionDto.of(operaciones.obtener(id));
    }

    @PostMapping("/operaciones")
    @ResponseStatus(HttpStatus.CREATED)
    public OperacionDto registrar(@Valid @RequestBody OperacionRequest req) {
        return OperacionDto.of(operaciones.registrar(req.nueva()));
    }

    @PostMapping("/operaciones/{id}/anulacion")
    public OperacionDto anular(@PathVariable Long id, @Valid @RequestBody AnulacionRequest req) {
        return OperacionDto.of(operaciones.anular(id, req.version(), req.motivo()));
    }

    static TipoOperacion tipoOperacion(String valor) {
        try {
            return TipoOperacion.valueOf(valor);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new pe.facturacion.common.error.ReglaNegocioException("El tipo es COBRO o PAGO");
        }
    }
}
