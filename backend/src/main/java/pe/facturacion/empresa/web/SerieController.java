package pe.facturacion.empresa.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.facturacion.common.dominio.CodigoSunat;
import pe.facturacion.empresa.aplicacion.SerieService;
import pe.facturacion.empresa.dominio.Serie;
import pe.facturacion.empresa.dominio.TipoComprobante;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/series")
public class SerieController {

    public record SerieRequest(
            @NotBlank(message = "Indica el tipo de comprobante") String tipoComprobante,
            @NotBlank(message = "La serie es obligatoria") String serie,
            @Min(value = 0, message = "El correlativo no puede ser negativo")
            @Max(value = 99_999_999, message = "Correlativo fuera de rango") long ultimoCorrelativo) {}

    public record EstadoRequest(@NotNull Boolean activo, Long version) {}

    public record SerieDto(Long id, String tipoComprobante, String tipoDescripcion, String serie, long correlativo,
                           boolean activo, long version) {
        static SerieDto of(Serie s) {
            return new SerieDto(s.getId(), s.getTipo().codigo(), s.getTipo().descripcion(), s.getSerie(),
                    s.getCorrelativo(), s.isActivo(), s.getVersion());
        }
    }

    public record OpcionDto(String codigo, String descripcion) {}

    private final SerieService service;

    public SerieController(SerieService service) {
        this.service = service;
    }

    @GetMapping
    public List<SerieDto> listar() {
        return service.listar().stream().map(SerieDto::of).toList();
    }

    @GetMapping("/tipos-comprobante")
    public List<OpcionDto> tipos() {
        return Arrays.stream(TipoComprobante.values()).map(t -> new OpcionDto(t.codigo(), t.descripcion())).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SerieDto crear(@Valid @RequestBody SerieRequest req) {
        return SerieDto.of(service.crear(CodigoSunat.deCodigo(TipoComprobante.class, req.tipoComprobante()),
                req.serie(), req.ultimoCorrelativo()));
    }

    @PutMapping("/{id}/estado")
    public SerieDto cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoRequest req) {
        return SerieDto.of(service.cambiarEstado(id, req.version(), req.activo()));
    }
}
