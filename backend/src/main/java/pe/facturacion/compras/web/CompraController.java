package pe.facturacion.compras.web;

import pe.facturacion.common.dominio.FormaPago;
import pe.facturacion.common.dominio.MedioPago;
import pe.facturacion.common.dominio.PagoInmediato;
import pe.facturacion.common.error.ReglaNegocioException;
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
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.web.PageResponse;
import pe.facturacion.compras.aplicacion.CompraService;
import pe.facturacion.compras.dominio.ComprobanteCompra;
import pe.facturacion.compras.dominio.EstadoCompra;
import pe.facturacion.compras.dominio.LineaCompra;
import pe.facturacion.compras.dominio.TipoComprobanteCompra;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/compras")
public class CompraController {

    public record LineaRequest(
            @NotNull(message = "Elige el producto") Long productoId,
            @NotNull(message = "Indica la cantidad") @DecimalMin(value = "0.0001", message = "Mayor que cero")
            @Digits(integer = 10, fraction = 4, message = "Hasta 4 decimales") BigDecimal cantidad,
            @NotNull(message = "Indica el precio") @DecimalMin(value = "0", message = "No puede ser negativo")
            @Digits(integer = 10, fraction = 10, message = "Precio fuera de rango") BigDecimal precioUnitario,
            @DecimalMin(value = "0", message = "No puede ser negativo")
            @Digits(integer = 10, fraction = 10, message = "Precio fuera de rango") BigDecimal precioVenta) {}

    public record CompraRequest(
            @NotNull(message = "Elige el proveedor") Long proveedorId,
            @NotBlank(message = "Indica el tipo de comprobante") String tipoComprobante,
            @NotBlank(message = "La serie es obligatoria") String serie,
            @NotNull(message = "El número es obligatorio") Integer numero,
            @NotNull(message = "Indica la fecha de emisión") LocalDate fechaEmision,
            @NotNull(message = "Elige el almacén") Long almacenId,
            String moneda,
            @Size(max = 300) String observacion,
            @NotEmpty(message = "Agrega al menos un producto") List<@Valid LineaRequest> lineas,
            String formaPago,
            LocalDate fechaVencimiento,
            /** Código del catálogo 59 si se pagó al registrarla; vacío si queda pendiente. */
            String pagoMedio,
            @Size(max = 40) String pagoNumeroOperacion) {

        CompraService.NuevaCompra nueva() {
            return new CompraService.NuevaCompra(proveedorId,
                    CodigoSunat.deCodigo(TipoComprobanteCompra.class, tipoComprobante), serie, numero, fechaEmision,
                    almacenId, moneda == null || moneda.isBlank() ? Moneda.SOLES : CodigoSunat.deCodigo(Moneda.class, moneda),
                    observacion, lineas.stream()
                    .map(l -> new CompraService.LineaPedida(l.productoId(), l.cantidad(), l.precioUnitario(), l.precioVenta()))
                    .toList(), formaPagoDe(formaPago), fechaVencimiento,
                    pagoMedio == null || pagoMedio.isBlank() ? null
                            : new PagoInmediato(CodigoSunat.deCodigo(MedioPago.class, pagoMedio), pagoNumeroOperacion));
        }
    }

    static FormaPago formaPagoDe(String valor) {
        if (valor == null || valor.isBlank()) return FormaPago.CONTADO;
        try {
            return FormaPago.valueOf(valor);
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException("La forma de pago es CONTADO o CREDITO");
        }
    }

    public record AnulacionRequest(@NotBlank(message = "Indica el motivo") @Size(max = 300) String motivo, Long version) {}

    public record Opcion(String codigo, String descripcion) {}

    public record ParametrosDto(BigDecimal margenVenta, BigDecimal tasaIgv, List<Opcion> tiposComprobante,
                                List<Opcion> monedas, List<Opcion> mediosPago) {}

    public record CompraFila(Long id, LocalDate fechaEmision, String tipoComprobante, String tipoDescripcion,
                             String referencia, String proveedorDocumento, String proveedorNombre, String moneda,
                             BigDecimal total, String estado, String formaPago, LocalDate fechaVencimiento) {
        static CompraFila of(ComprobanteCompra c) {
            return new CompraFila(c.getId(), c.getFechaEmision(), c.getTipo().codigo(), c.getTipo().descripcion(),
                    c.referencia(), c.getProveedorDocumento(), c.getProveedorNombre(), c.getMoneda().codigo(),
                    c.getTotal(), c.getEstado().name(), c.getFormaPago().name(), c.getFechaVencimiento());
        }
    }

    public record LineaDto(int numero, Long productoId, String codigo, String descripcion, BigDecimal cantidad,
                           BigDecimal precioUnitario, BigDecimal importe, BigDecimal base, BigDecimal igv,
                           BigDecimal costoUnitario, BigDecimal precioVenta, boolean controlaStock) {
        static LineaDto of(LineaCompra l) {
            return new LineaDto(l.getNumero(), l.getProductoId(), l.getProductoCodigo(), l.getProductoDescripcion(),
                    l.getCantidad(), l.getPrecioUnitario(), l.getImporte(), l.getBase(), l.getIgv(),
                    l.getCostoUnitario(), l.getPrecioVenta(), l.isControlaStock());
        }
    }

    public record CompraDto(Long id, Long proveedorId, String proveedorDocumento, String proveedorNombre,
                            String tipoComprobante, String tipoDescripcion, String serie, int numero, String referencia,
                            LocalDate fechaEmision, Long almacenId, String moneda, BigDecimal tipoCambio,
                            BigDecimal totalBase, BigDecimal totalIgv, BigDecimal total, String observacion,
                            String estado, String motivoAnulacion, List<LineaDto> lineas, LocalDateTime creadoEn,
                            long version, String formaPago, LocalDate fechaVencimiento) {
        static CompraDto of(ComprobanteCompra c) {
            return new CompraDto(c.getId(), c.getProveedorId(), c.getProveedorDocumento(), c.getProveedorNombre(),
                    c.getTipo().codigo(), c.getTipo().descripcion(), c.getSerie(), c.getNumero(), c.referencia(),
                    c.getFechaEmision(), c.getAlmacenId(), c.getMoneda().codigo(), c.getTipoCambio(), c.getTotalBase(),
                    c.getTotalIgv(), c.getTotal(), c.getObservacion(), c.getEstado().name(), c.getMotivoAnulacion(),
                    c.getLineas().stream().map(LineaDto::of).toList(), c.getCreadoEn(), c.getVersion(),
                    c.getFormaPago().name(), c.getFechaVencimiento());
        }
    }

    private final CompraService service;

    public CompraController(CompraService service) {
        this.service = service;
    }

    @GetMapping("/parametros")
    public ParametrosDto parametros() {
        CompraService.Parametros p = service.parametros();
        return new ParametrosDto(p.margenVenta(), p.tasaIgv(), opciones(TipoComprobanteCompra.values()), opciones(Moneda.values()),
                opciones(MedioPago.values()));
    }

    @GetMapping
    public PageResponse<CompraFila> listar(@RequestParam(required = false) String q,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                           @RequestParam(required = false) EstadoCompra estado,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(service.listar(q, desde, hasta, estado, PageResponse.pedido(page, size, Sort.unsorted())),
                CompraFila::of);
    }

    @GetMapping("/{id}")
    public CompraDto obtener(@PathVariable Long id) {
        return CompraDto.of(service.obtener(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CompraDto registrar(@Valid @RequestBody CompraRequest req) {
        return CompraDto.of(service.registrar(req.nueva()));
    }

    @PostMapping("/{id}/anulacion")
    public CompraDto anular(@PathVariable Long id, @Valid @RequestBody AnulacionRequest req) {
        return CompraDto.of(service.anular(id, req.version(), req.motivo()));
    }

    private static List<Opcion> opciones(CodigoSunat[] valores) {
        return Arrays.stream(valores).map(v -> new Opcion(v.codigo(), v.descripcion())).toList();
    }
}
