package pe.facturacion.terceros.web;

import jakarta.validation.Valid;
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
import pe.facturacion.terceros.aplicacion.ProveedorService;
import pe.facturacion.terceros.web.TerceroDtos.TerceroDto;
import pe.facturacion.terceros.web.TerceroDtos.TerceroRequest;

@RestController
@RequestMapping("/api/proveedores")
public class ProveedorController {

    private final ProveedorService service;

    public ProveedorController(ProveedorService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<TerceroDto> listar(@RequestParam(required = false) String q,
                                           @RequestParam(defaultValue = "false") boolean soloActivos,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(service.listar(q, soloActivos, PageResponse.pedido(page, size, Sort.by("nombre"))),
                TerceroDto::of);
    }


    @GetMapping("/{id}")
    public TerceroDto obtener(@PathVariable Long id) {
        return TerceroDto.of(service.obtener(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TerceroDto crear(@Valid @RequestBody TerceroRequest req) {
        return TerceroDto.of(service.crear(req.documento(), req.datos()));
    }

    @PutMapping("/{id}")
    public TerceroDto actualizar(@PathVariable Long id, @Valid @RequestBody TerceroRequest req) {
        return TerceroDto.of(service.actualizar(id, req.version(), req.documento(), req.datos(), req.activo()));
    }
}
