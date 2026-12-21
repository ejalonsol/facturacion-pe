package pe.facturacion.empresa;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.auth.AuthUser;
import pe.facturacion.auth.Current;
import pe.facturacion.common.ApiException;
import pe.facturacion.common.DocumentoValidator;
import pe.facturacion.common.PageResponse;
import pe.facturacion.empresa.EmpresaDtos.EmpresaDto;
import pe.facturacion.empresa.EmpresaDtos.EmpresaRequest;

@Service
public class EmpresaService {

    private final EmpresaRepository empresas;

    public EmpresaService(EmpresaRepository empresas) {
        this.empresas = empresas;
    }

    @Transactional(readOnly = true)
    public PageResponse<EmpresaDto> listar(String q, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("razonSocial"));
        return PageResponse.of(empresas.buscar(PageResponse.patron(q), pageable), EmpresaDto::of);
    }

    @Transactional(readOnly = true)
    public EmpresaDto obtener(Long id) {
        comprobarAdmin(id);
        return EmpresaDto.of(buscar(id));
    }

    @Transactional
    public EmpresaDto crear(EmpresaRequest req) {
        validarRuc(req.ruc());
        if (empresas.existsByRuc(req.ruc())) throw ApiException.conflicto("Ya existe una empresa con ese RUC");
        Empresa e = new Empresa();
        aplicar(e, req);
        return EmpresaDto.of(empresas.save(e));
    }

    @Transactional
    public EmpresaDto actualizar(Long id, EmpresaRequest req) {
        AuthUser u = comprobarAdmin(id);
        Empresa e = buscar(id);
        validarRuc(req.ruc());
        if (!e.getRuc().equals(req.ruc())) {
            if (!u.superadmin()) throw ApiException.prohibido("Solo el superadministrador puede cambiar el RUC");
            if (empresas.existsByRucAndIdNot(req.ruc(), id)) throw ApiException.conflicto("Ya existe una empresa con ese RUC");
        }
        if (req.activo() != null && req.activo() != e.isActivo() && !u.superadmin()) {
            throw ApiException.prohibido("Solo el superadministrador puede activar o desactivar empresas");
        }
        aplicar(e, req);
        return EmpresaDto.of(e);
    }

    /** El superadministrador accede a todas; un ADMIN solo a la empresa activa con la que trabaja. */
    private AuthUser comprobarAdmin(Long empresaId) {
        AuthUser u = Current.user();
        if (u.superadmin()) return u;
        if (u.esAdminEmpresa() && empresaId.equals(u.empresaId())) return u;
        throw ApiException.prohibido("No tienes permiso sobre esta empresa");
    }

    private Empresa buscar(Long id) {
        return empresas.findById(id).orElseThrow(() -> ApiException.noEncontrado("Empresa"));
    }

    private static void validarRuc(String ruc) {
        if (!DocumentoValidator.rucValido(ruc)) throw ApiException.invalido("El RUC no es válido");
    }

    private static void aplicar(Empresa e, EmpresaRequest r) {
        e.setRuc(r.ruc());
        e.setRazonSocial(r.razonSocial().trim());
        e.setNombreComercial(vacioANull(r.nombreComercial()));
        e.setDireccion(vacioANull(r.direccion()));
        e.setUbigeo(vacioANull(r.ubigeo()));
        e.setEmail(vacioANull(r.email()));
        e.setTelefono(vacioANull(r.telefono()));
        if (r.activo() != null) e.setActivo(r.activo());
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
