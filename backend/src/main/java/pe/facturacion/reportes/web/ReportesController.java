package pe.facturacion.reportes.web;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.facturacion.reportes.aplicacion.RegistroService;
import pe.facturacion.reportes.aplicacion.ResumenService;
import pe.facturacion.reportes.dominio.RegistroCompras;
import pe.facturacion.reportes.dominio.RegistroVentas;
import pe.facturacion.tesoreria.aplicacion.OperacionService;
import pe.facturacion.tesoreria.dominio.AntiguedadSaldos;
import pe.facturacion.ventas.aplicacion.ConsultaVentas;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Resumen del día, Registro de Ventas 14.1 y Registro de Compras 8.1 (en pantalla y en Excel). */
@RestController
@RequestMapping("/api/reportes")
public class ReportesController {

    static final MediaType XLSX = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    public record MontoDto(String moneda, BigDecimal monto, long cantidad) {}

    public record PendienteDto(String moneda, BigDecimal total, BigDecimal vencido) {}

    public record DeudorDto(String documento, String nombre, String moneda, BigDecimal vencido, BigDecimal total,
                            long diasMaximoVencido) {}

    /** Lo pendiente por moneda y los cinco terceros con más vencido. */
    public record CarteraDto(List<PendienteDto> pendiente, List<DeudorDto> principales) {
        static CarteraDto of(AntiguedadSaldos.Resultado r) {
            if (r == null) return null;
            return new CarteraDto(
                    r.totales().entrySet().stream().map(e -> new PendienteDto(e.getKey().codigo(), e.getValue().total(),
                            e.getValue().vencido())).toList(),
                    r.filas().stream().filter(f -> f.tramos().vencido().signum() > 0).limit(5)
                            .map(f -> new DeudorDto(f.documento(), f.nombre(), f.moneda().codigo(), f.tramos().vencido(),
                                    f.tramos().total(), f.diasMaximoVencido())).toList());
        }
    }

    public record ResumenDto(LocalDate hoy, List<MontoDto> ventasHoy, List<MontoDto> ventasMes, List<MontoDto> cobrosHoy,
                             CarteraDto porCobrar, List<MontoDto> pagosHoy, CarteraDto porPagar) {}

    private final RegistroService registros;
    private final ResumenService resumen;

    public ReportesController(RegistroService registros, ResumenService resumen) {
        this.registros = registros;
        this.resumen = resumen;
    }

    @GetMapping("/resumen")
    public ResumenDto resumen() {
        ResumenService.Resumen r = resumen.resumen();
        return new ResumenDto(r.hoy(), ventas(r.ventasHoy()), ventas(r.ventasMes()), operaciones(r.cobrosHoy()),
                CarteraDto.of(r.porCobrar()), operaciones(r.pagosHoy()), CarteraDto.of(r.porPagar()));
    }

    @GetMapping("/registro-ventas")
    public RegistroVentas.Resultado registroVentas(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth periodo) {
        return registros.ventas(periodo);
    }

    @GetMapping("/registro-compras")
    public RegistroCompras.Resultado registroCompras(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth periodo) {
        return registros.compras(periodo);
    }

    @GetMapping("/registro-ventas/excel")
    public ResponseEntity<byte[]> registroVentasExcel(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth periodo) {
        return descarga(registros.ventasExcel(periodo));
    }

    @GetMapping("/registro-compras/excel")
    public ResponseEntity<byte[]> registroComprasExcel(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth periodo) {
        return descarga(registros.comprasExcel(periodo));
    }

    private static ResponseEntity<byte[]> descarga(RegistroService.Archivo a) {
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(a.nombre()).build().toString())
                .body(a.contenido());
    }

    private static List<MontoDto> ventas(List<ConsultaVentas.Total> t) {
        return t == null ? null : t.stream().map(x -> new MontoDto(x.moneda().codigo(), x.monto(), x.comprobantes())).toList();
    }

    private static List<MontoDto> operaciones(List<OperacionService.Total> t) {
        return t == null ? null : t.stream().map(x -> new MontoDto(x.moneda().codigo(), x.monto(), x.operaciones())).toList();
    }
}
