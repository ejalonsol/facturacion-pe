package pe.facturacion.ventas.web;

import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.facturacion.common.web.PageResponse;
import pe.facturacion.ventas.aplicacion.CotizacionService;
import pe.facturacion.ventas.aplicacion.ImpresionVentas;
import pe.facturacion.ventas.dominio.EstadoCotizacion;
import pe.facturacion.ventas.web.VentaDtos.CotizacionDto;
import pe.facturacion.ventas.web.VentaDtos.CotizacionFila;
import pe.facturacion.ventas.web.VentaDtos.CotizacionRequest;
import pe.facturacion.ventas.web.VentaDtos.VersionRequest;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/ventas/cotizaciones")
public class CotizacionController {

    private final CotizacionService cotizaciones;
    private final ImpresionVentas impresion;

    public CotizacionController(CotizacionService cotizaciones, ImpresionVentas impresion) {
        this.cotizaciones = cotizaciones;
        this.impresion = impresion;
    }

    @GetMapping
    public PageResponse<CotizacionFila> listar(@RequestParam(required = false) String q,
                                               @RequestParam(required = false) EstadoCotizacion estado,
                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        LocalDate hoy = cotizaciones.hoy();
        return PageResponse.of(cotizaciones.listar(q, estado, desde, hasta, PageResponse.pedido(page, size, Sort.unsorted())),
                c -> CotizacionFila.of(c, hoy));
    }

    @GetMapping("/{id}")
    public CotizacionDto obtener(@PathVariable Long id) {
        return CotizacionDto.of(cotizaciones.obtener(id), cotizaciones.hoy());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CotizacionDto crear(@Valid @RequestBody CotizacionRequest req) {
        return CotizacionDto.of(cotizaciones.crear(req.nueva()), cotizaciones.hoy());
    }

    @PostMapping("/{id}/anulacion")
    public CotizacionDto anular(@PathVariable Long id, @RequestBody VersionRequest req) {
        return CotizacionDto.of(cotizaciones.anular(id, req.version()), cotizaciones.hoy());
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        return ComprobanteVentaController.pdf(impresion.cotizacion(id));
    }
}
