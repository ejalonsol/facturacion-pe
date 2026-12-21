package pe.facturacion.empresa;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.facturacion.common.PageResponse;
import pe.facturacion.empresa.EmpresaDtos.EmpresaDto;
import pe.facturacion.empresa.EmpresaDtos.EmpresaRequest;

@RestController
@RequestMapping("/api/empresas")
public class EmpresaController {

    private final EmpresaService service;

    public EmpresaController(EmpresaService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPERADMIN')")
    public PageResponse<EmpresaDto> listar(@RequestParam(required = false) String q,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return service.listar(q, page, size);
    }

    @GetMapping("/{id}")
    public EmpresaDto obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPERADMIN')")
    public EmpresaDto crear(@Valid @RequestBody EmpresaRequest req) {
        return service.crear(req);
    }

    @PutMapping("/{id}")
    public EmpresaDto actualizar(@PathVariable Long id, @Valid @RequestBody EmpresaRequest req) {
        return service.actualizar(id, req);
    }
}
