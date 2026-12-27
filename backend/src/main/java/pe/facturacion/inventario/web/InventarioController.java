package pe.facturacion.inventario.web;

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
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido;
import pe.facturacion.catalogo.aplicacion.CatalogoCompartido.ProductoResumen;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.dominio.CodigoSunat;
import pe.facturacion.common.web.PageResponse;
import pe.facturacion.inventario.aplicacion.ConsultasInventario;
import pe.facturacion.inventario.aplicacion.DocumentoInventarioService;
import pe.facturacion.inventario.aplicacion.PeriodoService;
import pe.facturacion.inventario.dominio.DocumentoInventario;
import pe.facturacion.inventario.dominio.LineaDocumentoInventario;
import pe.facturacion.inventario.dominio.OperacionInventario;
import pe.facturacion.inventario.dominio.PeriodoInventario;
import pe.facturacion.inventario.dominio.Sentido;
import pe.facturacion.inventario.dominio.TipoDocumentoInventario;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/inventario")
public class InventarioController {

    public record LineaRequest(
            @NotNull(message = "Elige el producto") Long productoId,
            @NotNull(message = "Indica la cantidad") @DecimalMin(value = "0.0001", message = "Mayor que cero")
            @Digits(integer = 10, fraction = 4, message = "Hasta 4 decimales") BigDecimal cantidad,
            @DecimalMin(value = "0", message = "No puede ser negativo")
            @Digits(integer = 12, fraction = 6, message = "Hasta 6 decimales") BigDecimal costoUnitario) {

        DocumentoInventario.Linea linea() {
            return new DocumentoInventario.Linea(productoId, cantidad, costoUnitario);
        }
    }

    public record AjusteRequest(
            @NotNull(message = "Indica la fecha") LocalDate fecha,
            @NotNull(message = "Elige el almacén") Long almacenId,
            @NotBlank(message = "Elige el motivo") String operacion,
            @NotNull(message = "Indica entrada o salida") Sentido sentido,
            @Size(max = 300) String observacion,
            @NotEmpty(message = "Agrega al menos un producto") List<@Valid LineaRequest> lineas) {}

    public record TransferenciaRequest(
            @NotNull(message = "Indica la fecha") LocalDate fecha,
            @NotNull(message = "Elige el almacén de origen") Long almacenId,
            @NotNull(message = "Elige el almacén de destino") Long almacenDestinoId,
            @Size(max = 300) String observacion,
            @NotEmpty(message = "Agrega al menos un producto") List<@Valid LineaRequest> lineas) {}

    public record AnulacionRequest(@NotBlank(message = "Indica el motivo") @Size(max = 300) String motivo, Long version) {}

    public record MesRequest(@NotNull(message = "Indica el mes") YearMonth mes) {}

    public record Opcion(String codigo, String descripcion, List<Sentido> sentidos) {}

    public record LineaDocumentoDto(int numero, Long productoId, String codigo, String descripcion, BigDecimal cantidad,
                                    BigDecimal costoUnitario) {}

    public record DocumentoDto(Long id, String tipo, String referencia, LocalDate fecha, Long almacenId,
                               Long almacenDestinoId, String operacion, String operacionDescripcion, Sentido sentido,
                               String observacion, boolean anulado, String motivoAnulacion,
                               List<LineaDocumentoDto> lineas, long version) {
        static DocumentoDto of(DocumentoInventario d) {
            return of(d, null);
        }

        /** Con las líneas, nombrando cada producto. */
        static DocumentoDto of(DocumentoInventario d, Map<Long, ProductoResumen> productos) {
            boolean conLineas = productos != null;
            return new DocumentoDto(d.getId(), d.getTipo().name(), d.referencia(), d.getFecha(), d.getAlmacenId(),
                    d.getAlmacenDestinoId(), d.getOperacion().codigo(), d.getOperacion().descripcion(), d.getSentido(),
                    d.getObservacion(), d.isAnulado(), d.getMotivoAnulacion(),
                    conLineas ? d.getLineas().stream().map(l -> {
                        ProductoResumen p = productos.get(l.getProductoId());
                        return new LineaDocumentoDto(l.getNumero(), l.getProductoId(), p == null ? "?" : p.codigo(),
                                p == null ? "" : p.descripcion(), l.getCantidad(), l.getCostoUnitario());
                    }).toList() : null,
                    d.getVersion());
        }
    }

    public record PeriodoDto(String mes, boolean cerrado, LocalDateTime cerradoEn, LocalDateTime reabiertoEn) {
        static PeriodoDto of(PeriodoInventario p) {
            return new PeriodoDto(p.mes().toString(), p.isCerrado(), p.getCerradoEn(), p.getReabiertoEn());
        }
    }

    public record EstadoPeriodosDto(String cerradoHasta, String siguienteACerrar, List<PeriodoDto> historial) {}

    private final ConsultasInventario consultas;
    private final DocumentoInventarioService documentos;
    private final PeriodoService periodos;
    private final CatalogoCompartido catalogo;

    public InventarioController(ConsultasInventario consultas, DocumentoInventarioService documentos,
                                PeriodoService periodos, CatalogoCompartido catalogo) {
        this.consultas = consultas;
        this.documentos = documentos;
        this.periodos = periodos;
        this.catalogo = catalogo;
    }

    private DocumentoDto detalle(DocumentoInventario d) {
        return DocumentoDto.of(d, catalogo.resumenes(d.getLineas().stream().map(LineaDocumentoInventario::getProductoId).toList()));
    }

    @GetMapping("/operaciones-ajuste")
    public List<Opcion> operacionesDeAjuste() {
        return Arrays.stream(OperacionInventario.values()).filter(OperacionInventario::esDeAjuste)
                .map(o -> new Opcion(o.codigo(), o.descripcion(),
                        Arrays.stream(Sentido.values()).filter(o::admite).toList()))
                .toList();
    }

    @GetMapping("/stock")
    public PageResponse<ConsultasInventario.StockFila> stock(@RequestParam(required = false) Long almacenId,
                                                             @RequestParam(required = false) String q,
                                                             @RequestParam(defaultValue = "false") boolean bajoMinimo,
                                                             @RequestParam(defaultValue = "false") boolean conSaldo,
                                                             @RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(consultas.stock(almacenId, q, bajoMinimo, conSaldo, PageResponse.pedido(page, size, Sort.unsorted())),
                f -> f);
    }

    @GetMapping("/movimientos")
    public PageResponse<ConsultasInventario.MovimientoFila> movimientos(
            @RequestParam(required = false) Long almacenId, @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(consultas.movimientos(almacenId, productoId, desde, hasta,
                PageResponse.pedido(page, size, Sort.unsorted())), f -> f);
    }

    @GetMapping("/kardex")
    public ConsultasInventario.KardexVista kardex(
            @RequestParam Long productoId, @RequestParam Long almacenId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return consultas.kardex(productoId, almacenId, desde, hasta);
    }

    @GetMapping("/valorizacion")
    public ConsultasInventario.Valorizacion valorizacion(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) Long almacenId,
            @RequestParam(required = false) String categoria) {
        return consultas.valorizacion(fecha, almacenId, filtroCategoria(categoria));
    }

    /** categoria: vacía = todas; «ninguna» = productos sin categoría; si no, el id de la categoría. */
    static ConsultasInventario.FiltroCategoria filtroCategoria(String categoria) {
        if (categoria == null || categoria.isBlank()) return ConsultasInventario.FiltroCategoria.TODAS;
        if (categoria.equals("ninguna")) return ConsultasInventario.FiltroCategoria.SIN_CATEGORIA;
        try {
            return new ConsultasInventario.FiltroCategoria.Una(Long.parseLong(categoria));
        } catch (NumberFormatException e) {
            throw new ReglaNegocioException("La categoría no es válida");
        }
    }

    @GetMapping("/documentos")
    public PageResponse<DocumentoDto> documentos(@RequestParam(required = false) TipoDocumentoInventario tipo,
                                                 @RequestParam(required = false) Long almacenId,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(documentos.listar(tipo, almacenId, PageResponse.pedido(page, size, Sort.unsorted())),
                DocumentoDto::of);
    }

    @GetMapping("/documentos/{id}")
    public DocumentoDto documento(@PathVariable Long id) {
        return detalle(documentos.obtener(id));
    }

    @PostMapping("/ajustes")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoDto ajustar(@Valid @RequestBody AjusteRequest r) {
        return detalle(documentos.registrarAjuste(r.fecha(), r.almacenId(),
                CodigoSunat.deCodigo(OperacionInventario.class, r.operacion()), r.sentido(), r.observacion(),
                r.lineas().stream().map(LineaRequest::linea).toList()));
    }

    @PostMapping("/transferencias")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoDto transferir(@Valid @RequestBody TransferenciaRequest r) {
        return detalle(documentos.registrarTransferencia(r.fecha(), r.almacenId(), r.almacenDestinoId(),
                r.observacion(), r.lineas().stream().map(LineaRequest::linea).toList()));
    }

    @PostMapping("/documentos/{id}/anulacion")
    public DocumentoDto anular(@PathVariable Long id, @Valid @RequestBody AnulacionRequest r) {
        return detalle(documentos.anular(id, r.version(), r.motivo()));
    }

    @GetMapping("/periodos")
    public EstadoPeriodosDto periodos() {
        PeriodoService.Estado e = periodos.estado();
        return new EstadoPeriodosDto(e.cerradoHasta().map(YearMonth::toString).orElse(null),
                e.siguienteACerrar().toString(), e.historial().stream().map(PeriodoDto::of).toList());
    }

    @PostMapping("/periodos/cierre")
    public PeriodoDto cerrar(@Valid @RequestBody MesRequest r) {
        return PeriodoDto.of(periodos.cerrar(r.mes()));
    }

    @PostMapping("/periodos/reapertura")
    public PeriodoDto reabrir(@Valid @RequestBody MesRequest r) {
        return PeriodoDto.of(periodos.reabrir(r.mes()));
    }
}
