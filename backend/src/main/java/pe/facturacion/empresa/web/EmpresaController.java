package pe.facturacion.empresa.web;

import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.aplicacion.LogoEmpresaService;
import pe.facturacion.empresa.dominio.Empresa;
import java.io.IOException;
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
    private final LogoEmpresaService logos;
    private final ConsultaEmpresas consulta;

    public EmpresaController(EmpresaService service, LogoEmpresaService logos, ConsultaEmpresas consulta) {
        this.service = service;
        this.logos = logos;
        this.consulta = consulta;
    }

    @GetMapping
    public PageResponse<EmpresaDto> listar(@RequestParam(required = false) String q,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        var pagina = service.listar(q, PageResponse.pedido(page, size, Sort.by("razonSocial")));
        return PageResponse.of(pagina, e -> EmpresaDto.of(e, false));
    }

    @GetMapping("/{id}")
    public EmpresaDto obtener(@PathVariable Long id) {
        return dto(service.obtener(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmpresaDto crear(@Valid @RequestBody EmpresaRequest req) {
        return dto(service.crear(req.ruc(), req.datos()));
    }

    @PutMapping("/{id}")
    public EmpresaDto actualizar(@PathVariable Long id, @Valid @RequestBody EmpresaRequest req) {
        return dto(service.actualizar(id, req.version(), req.ruc(), req.datos(), req.activo()));
    }

    // --- Logo para el PDF de los comprobantes --------------------------------------

    @PutMapping(path = "/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void subirLogo(@PathVariable Long id, @RequestPart("archivo") MultipartFile archivo) throws IOException {
        logos.subir(id, archivo.getOriginalFilename(), archivo.getBytes());
    }

    @GetMapping("/{id}/logo")
    public ResponseEntity<byte[]> logo(@PathVariable Long id,
                                       @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String etag) {
        var archivo = logos.obtener(id);
        String propio = "\"" + archivo.sha256() + "\"";
        var cache = CacheControl.noCache().cachePrivate();
        if (propio.equals(etag)) return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(propio).cacheControl(cache).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(archivo.tipoMime()))
                .eTag(propio)
                .cacheControl(cache)
                .header("X-Content-Type-Options", "nosniff")
                .body(archivo.contenido());
    }

    @DeleteMapping("/{id}/logo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarLogo(@PathVariable Long id) {
        logos.quitar(id);
    }

    private EmpresaDto dto(Empresa e) {
        return EmpresaDto.of(e, consulta.tieneLogo(e.getId()));
    }
}
