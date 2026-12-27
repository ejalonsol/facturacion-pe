package pe.facturacion.ventas.web;

import pe.facturacion.common.dominio.MedioPago;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.catalogo.dominio.CodigoDetraccion;
import pe.facturacion.common.dominio.CodigoSunat;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.web.PageResponse;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.ventas.aplicacion.EnvioCorreoService;
import pe.facturacion.ventas.aplicacion.ImpresionVentas;
import pe.facturacion.ventas.aplicacion.NotaService;
import pe.facturacion.ventas.aplicacion.VentaService;
import pe.facturacion.ventas.dominio.EstadoComprobante;
import pe.facturacion.ventas.dominio.MotivoNotaCredito;
import pe.facturacion.ventas.dominio.MotivoNotaDebito;
import pe.facturacion.ventas.web.VentaDtos.AnulacionRequest;
import pe.facturacion.ventas.web.VentaDtos.ComprobanteDto;
import pe.facturacion.ventas.web.VentaDtos.ComprobanteFila;
import pe.facturacion.ventas.web.VentaDtos.DetraccionTasaDto;
import pe.facturacion.ventas.web.VentaDtos.DisponibleDto;
import pe.facturacion.ventas.web.VentaDtos.EnvioDto;
import pe.facturacion.ventas.web.VentaDtos.EnvioRequest;
import pe.facturacion.ventas.web.VentaDtos.MotivoDto;
import pe.facturacion.ventas.web.VentaDtos.NotaRequest;
import pe.facturacion.ventas.web.VentaDtos.Opcion;
import pe.facturacion.ventas.web.VentaDtos.ParametrosDto;
import pe.facturacion.ventas.web.VentaDtos.SerieDto;
import pe.facturacion.ventas.web.VentaDtos.VentaRequest;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/ventas")
public class ComprobanteVentaController {

    private final VentaService ventas;
    private final NotaService notas;
    private final ImpresionVentas impresion;
    private final EnvioCorreoService envios;

    public ComprobanteVentaController(VentaService ventas, NotaService notas, ImpresionVentas impresion,
                                      EnvioCorreoService envios) {
        this.ventas = ventas;
        this.notas = notas;
        this.impresion = impresion;
        this.envios = envios;
    }

    @GetMapping("/parametros")
    public ParametrosDto parametros() {
        VentaService.Parametros p = ventas.parametros();
        return new ParametrosDto(p.tasaIgv(), p.umbralBoletaSinDocumento(), p.diasEmisionAtrasada(), p.hoy(),
                p.series().stream().map(s -> new SerieDto(s.tipo().codigo(), s.serie(), s.siguiente())).toList(),
                p.correoConfigurado(), p.cuentaDetracciones(), opciones(Moneda.values()), opciones(AfectacionIgv.values()),
                Arrays.stream(MotivoNotaCredito.values())
                        .map(m -> new MotivoDto(m.codigo(), m.descripcion(), m.alcance().name(), m.devuelveStock())).toList(),
                opciones(MotivoNotaDebito.values()),
                Arrays.stream(CodigoDetraccion.values())
                        .map(d -> new DetraccionTasaDto(d.codigo(), d.descripcion(), d.porcentaje(), d.umbral())).toList(),
                opciones(MedioPago.values()));
    }

    /** @param notas true: solo notas; false: solo facturas y boletas; sin valor: todos */
    @GetMapping("/comprobantes")
    public PageResponse<ComprobanteFila> listar(@RequestParam(required = false) String q,
                                                @RequestParam(required = false) String tipo,
                                                @RequestParam(required = false) Boolean notas,
                                                @RequestParam(required = false) EstadoComprobante estado,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        TipoComprobante t = tipo == null || tipo.isBlank() ? null : CodigoSunat.deCodigo(TipoComprobante.class, tipo);
        return PageResponse.of(ventas.listar(q, t, notas, estado, desde, hasta, PageResponse.pedido(page, size, Sort.unsorted())),
                ComprobanteFila::of);
    }

    @GetMapping("/comprobantes/{id}")
    public ComprobanteDto obtener(@PathVariable Long id) {
        return ComprobanteDto.of(ventas.obtener(id));
    }

    @PostMapping("/comprobantes")
    @ResponseStatus(HttpStatus.CREATED)
    public ComprobanteDto emitir(@Valid @RequestBody VentaRequest req) {
        return ComprobanteDto.of(ventas.emitir(req.nueva()));
    }

    @PostMapping("/comprobantes/{id}/anulacion")
    public ComprobanteDto anular(@PathVariable Long id, @Valid @RequestBody AnulacionRequest req) {
        return ComprobanteDto.of(ventas.anular(id, req.version(), req.motivo()));
    }

    /** Se abre en el navegador (inline); el nombre sirve al guardarlo. */
    @GetMapping("/comprobantes/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        return pdf(impresion.comprobante(id));
    }

    @GetMapping("/comprobantes/{id}/envios")
    public List<EnvioDto> envios(@PathVariable Long id) {
        return envios.deComprobante(id).stream().map(EnvioDto::of).toList();
    }

    @PostMapping("/comprobantes/{id}/envios")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public EnvioDto enviar(@PathVariable Long id, @Valid @RequestBody EnvioRequest req) {
        return EnvioDto.of(envios.reenviar(id, req.destinatario()));
    }

    /** Lo que queda de cada línea y del total, para preparar una nota de crédito. */
    @GetMapping("/comprobantes/{id}/disponible")
    public DisponibleDto disponible(@PathVariable Long id) {
        return DisponibleDto.of(notas.disponible(id));
    }

    @PostMapping("/notas")
    @ResponseStatus(HttpStatus.CREATED)
    public ComprobanteDto emitirNota(@Valid @RequestBody NotaRequest req) {
        // Con el documento que modifica, como en el detalle.
        return ComprobanteDto.of(ventas.obtener(notas.emitir(req.nueva()).getId()));
    }

    static ResponseEntity<byte[]> pdf(ImpresionVentas.Pdf pdf) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(pdf.nombreArchivo(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(pdf.contenido());
    }

    static List<Opcion> opciones(CodigoSunat[] valores) {
        return Arrays.stream(valores).map(v -> new Opcion(v.codigo(), v.descripcion())).toList();
    }
}
