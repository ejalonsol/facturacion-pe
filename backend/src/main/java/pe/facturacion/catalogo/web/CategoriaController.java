package pe.facturacion.catalogo.web;

import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.facturacion.catalogo.aplicacion.CategoriaService;
import pe.facturacion.catalogo.web.CatalogoDtos.CategoriaDto;
import pe.facturacion.catalogo.web.CatalogoDtos.CategoriaRequest;
import pe.facturacion.common.web.PageResponse;

@RestController
@RequestMapping("/api/categorias")
public class CategoriaController {

    private final CategoriaService service;

    public CategoriaController(CategoriaService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<CategoriaDto> listar(@RequestParam(required = false) String q,
                                             @RequestParam(defaultValue = "false") boolean soloActivas,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(service.listar(q, soloActivas, PageResponse.pedido(page, size, Sort.by("nombre"))),
                CategoriaDto::of);
    }

    @GetMapping("/{id}")
    public CategoriaDto obtener(@PathVariable Long id) {
        return CategoriaDto.of(service.obtener(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoriaDto crear(@Valid @RequestBody CategoriaRequest req) {
        return CategoriaDto.of(service.crear(req.nombre(), req.descripcion()));
    }

    @PutMapping("/{id}")
    public CategoriaDto actualizar(@PathVariable Long id, @Valid @RequestBody CategoriaRequest req) {
        return CategoriaDto.of(service.actualizar(id, req.version(), req.nombre(), req.descripcion(), req.activo()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        service.eliminar(id);
    }
}
