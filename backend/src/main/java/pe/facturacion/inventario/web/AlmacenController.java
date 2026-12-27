package pe.facturacion.inventario.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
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
import pe.facturacion.inventario.aplicacion.AlmacenService;
import pe.facturacion.inventario.dominio.Almacen;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/almacenes")
public class AlmacenController {

    public record AlmacenRequest(
            @NotBlank(message = "El código es obligatorio") @Size(max = 10) String codigo,
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 100) String nombre,
            @Size(max = 300) String direccion,
            Boolean activo,
            Long version) {}

    public record AlmacenDto(Long id, String codigo, String nombre, String direccion, boolean activo,
                             LocalDateTime creadoEn, long version) {
        static AlmacenDto of(Almacen a) {
            return new AlmacenDto(a.getId(), a.getCodigo(), a.getNombre(), a.getDireccion(), a.isActivo(),
                    a.getCreadoEn(), a.getVersion());
        }
    }

    private final AlmacenService service;

    public AlmacenController(AlmacenService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<AlmacenDto> listar(@RequestParam(required = false) String q,
                                           @RequestParam(defaultValue = "false") boolean soloActivos,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(service.listar(q, soloActivos, PageResponse.pedido(page, size, Sort.by("codigo"))),
                AlmacenDto::of);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AlmacenDto crear(@Valid @RequestBody AlmacenRequest req) {
        return AlmacenDto.of(service.crear(req.codigo(), req.nombre(), req.direccion()));
    }

    @PutMapping("/{id}")
    public AlmacenDto actualizar(@PathVariable Long id, @Valid @RequestBody AlmacenRequest req) {
        return AlmacenDto.of(service.actualizar(id, req.version(), req.codigo(), req.nombre(), req.direccion(),
                req.activo()));
    }
}
