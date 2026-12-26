package pe.facturacion.empresa.web;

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
import pe.facturacion.empresa.aplicacion.EmpresaService;
import pe.facturacion.empresa.web.EmpresaDtos.EmpresaDto;
import pe.facturacion.empresa.web.EmpresaDtos.EmpresaRequest;

/** Solo traduce HTTP; permisos y reglas están en la capa de aplicación. */
@RestController
@RequestMapping("/api/empresas")
public class EmpresaController {

    private final EmpresaService service;

    public EmpresaController(EmpresaService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<EmpresaDto> listar(@RequestParam(required = false) String q,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        var pagina = service.listar(q, PageResponse.pedido(page, size, Sort.by("razonSocial")));
        return PageResponse.of(pagina, EmpresaDto::of);
    }

    @GetMapping("/{id}")
    public EmpresaDto obtener(@PathVariable Long id) {
        return EmpresaDto.of(service.obtener(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmpresaDto crear(@Valid @RequestBody EmpresaRequest req) {
        return EmpresaDto.of(service.crear(req.ruc(), req.datos()));
    }

    @PutMapping("/{id}")
    public EmpresaDto actualizar(@PathVariable Long id, @Valid @RequestBody EmpresaRequest req) {
        return EmpresaDto.of(service.actualizar(id, req.version(), req.ruc(), req.datos(), req.activo()));
    }
}
