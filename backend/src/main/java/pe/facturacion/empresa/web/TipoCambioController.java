package pe.facturacion.empresa.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.facturacion.common.web.PageResponse;
import pe.facturacion.empresa.aplicacion.TipoCambioService;
import pe.facturacion.empresa.dominio.TipoCambio;

import java.math.BigDecimal;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/tipos-cambio")
public class TipoCambioController {

    public record TipoCambioRequest(
            @NotNull(message = "Indica la fecha") LocalDate fecha,
            @NotNull(message = "Indica la compra") @Positive(message = "Mayor que cero")
            @Digits(integer = 6, fraction = 3, message = "Máximo 3 decimales") BigDecimal compra,
            @NotNull(message = "Indica la venta") @Positive(message = "Mayor que cero")
            @Digits(integer = 6, fraction = 3, message = "Máximo 3 decimales") BigDecimal venta,
            Long version) {}

    public record TipoCambioDto(Long id, LocalDate fecha, BigDecimal compra, BigDecimal venta, long version) {
        static TipoCambioDto of(TipoCambio t) {
            return new TipoCambioDto(t.getId(), t.getFecha(), t.getCompra(), t.getVenta(), t.getVersion());
        }
    }

    private final TipoCambioService service;

    public TipoCambioController(TipoCambioService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<TipoCambioDto> listar(@RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(service.listar(PageResponse.pedido(page, size, org.springframework.data.domain.Sort.unsorted())),
                TipoCambioDto::of);
    }

    /** El del día indicado, o 404 si aún no se registró. */
    @GetMapping("/{fecha}")
    public ResponseEntity<TipoCambioDto> delDia(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return ResponseEntity.of(service.delDia(fecha).map(TipoCambioDto::of));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TipoCambioDto registrar(@Valid @RequestBody TipoCambioRequest req) {
        return TipoCambioDto.of(service.registrar(req.fecha(), req.compra(), req.venta()));
    }

    @PutMapping("/id/{id}")
    public TipoCambioDto actualizar(@PathVariable Long id, @Valid @RequestBody TipoCambioRequest req) {
        return TipoCambioDto.of(service.actualizar(id, req.version(), req.compra(), req.venta()));
    }
}
