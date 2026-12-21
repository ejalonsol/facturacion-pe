package pe.facturacion.usuario;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.auth.AuthUser;
import pe.facturacion.auth.Current;
import pe.facturacion.auth.RefreshTokenRepository;
import pe.facturacion.common.ApiException;
import pe.facturacion.common.PageResponse;
import pe.facturacion.empresa.Empresa;
import pe.facturacion.empresa.EmpresaRepository;
import pe.facturacion.usuario.UsuarioDtos.AccesoDto;
import pe.facturacion.usuario.UsuarioDtos.AccesoRequest;
import pe.facturacion.usuario.UsuarioDtos.UsuarioDto;
import pe.facturacion.usuario.UsuarioDtos.UsuarioRequest;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Gestión de usuarios.
 * <ul>
 *   <li>Superadministrador: todos los usuarios, todas las empresas, puede crear otros superadministradores.</li>
 *   <li>ADMIN de una empresa: solo los usuarios de la empresa activa y solo su rol en ella.</li>
 * </ul>
 */
@Service
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final UsuarioEmpresaRepository accesos;
    private final EmpresaRepository empresas;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;

    public UsuarioService(UsuarioRepository usuarios, UsuarioEmpresaRepository accesos, EmpresaRepository empresas,
                          RefreshTokenRepository refreshTokens, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.accesos = accesos;
        this.empresas = empresas;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public PageResponse<UsuarioDto> listar(String q, int page, int size) {
        AuthUser yo = requiereAdmin();
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("nombre"));
        String patron = PageResponse.patron(q);
        var pagina = yo.superadmin()
                ? usuarios.buscar(patron, pageable)
                : usuarios.buscarEnEmpresa(yo.empresaId(), patron, pageable);
        return PageResponse.of(pagina, u -> dto(u, yo));
    }

    @Transactional(readOnly = true)
    public UsuarioDto obtener(Long id) {
        AuthUser yo = requiereAdmin();
        Usuario u = buscar(id);
        comprobarAlcance(yo, u);
        return dto(u, yo);
    }

    @Transactional
    public UsuarioDto crear(UsuarioRequest req) {
        AuthUser yo = requiereAdmin();
        String email = req.email().trim().toLowerCase();
        if (usuarios.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflicto("Ya existe un usuario con ese email");
        }
        if (req.password() == null || req.password().length() < 8) {
            throw ApiException.invalido("La contraseña inicial debe tener al menos 8 caracteres");
        }
        boolean superadmin = Boolean.TRUE.equals(req.superadmin());
        if (superadmin && !yo.superadmin()) throw ApiException.prohibido("Solo un superadministrador puede crear otro");

        Map<Long, Rol> nuevos = accesosPermitidos(yo, req.accesos());
        if (!superadmin && nuevos.isEmpty()) throw ApiException.invalido("Asigna al menos una empresa con su rol");

        Usuario u = new Usuario();
        u.setNombre(req.nombre().trim());
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(req.password()));
        u.setSuperadmin(superadmin);
        u.setActivo(req.activo() == null || req.activo());
        u.setDebeCambiarClave(true); // la contraseña la puso otra persona
        usuarios.save(u);
        nuevos.forEach((empresaId, rol) -> accesos.save(new UsuarioEmpresa(u, empresa(empresaId), rol)));
        return dto(u, yo);
    }

    @Transactional
    public UsuarioDto actualizar(Long id, UsuarioRequest req) {
        AuthUser yo = requiereAdmin();
        Usuario u = buscar(id);
        comprobarAlcance(yo, u);
        boolean soyYo = u.getId().equals(yo.id());

        String email = req.email().trim().toLowerCase();
        if (usuarios.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw ApiException.conflicto("Ya existe un usuario con ese email");
        }
        boolean activo = req.activo() == null ? u.isActivo() : req.activo();
        boolean superadmin = req.superadmin() == null ? u.isSuperadmin() : req.superadmin();
        if (soyYo && !activo) throw ApiException.invalido("No puedes desactivar tu propio usuario");
        if (superadmin != u.isSuperadmin()) {
            if (!yo.superadmin()) throw ApiException.prohibido("Solo un superadministrador puede cambiar ese permiso");
            if (soyYo) throw ApiException.invalido("No puedes quitarte tu propio permiso de superadministrador");
        }

        u.setNombre(req.nombre().trim());
        u.setEmail(email);
        u.setActivo(activo);
        u.setSuperadmin(superadmin);
        boolean cerrarSesiones = !activo;
        if (req.password() != null && !req.password().isBlank()) {
            if (req.password().length() < 8) throw ApiException.invalido("La contraseña debe tener al menos 8 caracteres");
            u.setPasswordHash(encoder.encode(req.password()));
            u.setDebeCambiarClave(!soyYo);
            cerrarSesiones = true;
        }

        reemplazarAccesos(yo, u, accesosPermitidos(yo, req.accesos()), soyYo);
        if (cerrarSesiones && !soyYo) refreshTokens.revocarTodos(u.getId());
        return dto(u, yo);
    }

    /**
     * Superadministrador: la lista sustituye todos los accesos del usuario.
     * ADMIN: solo se toca el acceso a la empresa activa (se pone, cambia o quita).
     */
    private void reemplazarAccesos(AuthUser yo, Usuario u, Map<Long, Rol> nuevos, boolean soyYo) {
        List<UsuarioEmpresa> actuales = accesos.findByUsuarioId(u.getId());
        for (UsuarioEmpresa ue : actuales) {
            Long empresaId = ue.getEmpresa().getId();
            if (!yo.superadmin() && !empresaId.equals(yo.empresaId())) continue; // fuera de su alcance
            Rol rol = nuevos.remove(empresaId);
            if (soyYo && !yo.superadmin() && ue.getRol() == Rol.ADMIN && rol != Rol.ADMIN) {
                throw ApiException.invalido("No puedes quitarte tu propio rol de administrador");
            }
            if (rol == null) accesos.delete(ue);
            else ue.setRol(rol);
        }
        nuevos.forEach((empresaId, rol) -> accesos.save(new UsuarioEmpresa(u, empresa(empresaId), rol)));
        if (!u.isSuperadmin() && accesos.findByUsuarioId(u.getId()).isEmpty()) {
            throw ApiException.invalido("El usuario debe tener al menos una empresa con su rol. "
                    + "Si ya no debe entrar, desactívalo.");
        }
    }

    /** Filtra y valida los accesos pedidos según lo que puede asignar quien hace la petición. */
    private Map<Long, Rol> accesosPermitidos(AuthUser yo, List<AccesoRequest> pedidos) {
        Map<Long, Rol> res = new LinkedHashMap<>();
        if (pedidos == null) return res;
        for (AccesoRequest a : pedidos) {
            if (a == null || a.empresaId() == null || a.rol() == null) continue;
            if (!yo.superadmin() && !a.empresaId().equals(yo.empresaId())) {
                throw ApiException.prohibido("Solo puedes asignar roles en la empresa con la que estás trabajando");
            }
            res.put(a.empresaId(), a.rol());
        }
        return res;
    }

    private void comprobarAlcance(AuthUser yo, Usuario u) {
        if (yo.superadmin()) return;
        if (u.isSuperadmin()) throw ApiException.prohibido("No puedes modificar a un superadministrador");
        if (accesos.findByUsuarioIdAndEmpresaId(u.getId(), yo.empresaId()).isEmpty()) {
            throw ApiException.noEncontrado("Usuario");
        }
    }

    private static AuthUser requiereAdmin() {
        AuthUser yo = Current.user();
        if (yo.superadmin()) return yo;
        if (yo.empresaId() != null && yo.rol() == Rol.ADMIN) return yo;
        throw ApiException.prohibido("Solo los administradores gestionan usuarios");
    }

    private UsuarioDto dto(Usuario u, AuthUser yo) {
        List<AccesoDto> lista = accesos.findByUsuarioId(u.getId()).stream()
                .filter(ue -> yo.superadmin() || Objects.equals(ue.getEmpresa().getId(), yo.empresaId()))
                .map(ue -> new AccesoDto(ue.getEmpresa().getId(), ue.getEmpresa().getRuc(),
                        ue.getEmpresa().getRazonSocial(), ue.getRol()))
                .toList();
        return new UsuarioDto(u.getId(), u.getNombre(), u.getEmail(), u.isSuperadmin(), u.isActivo(),
                u.isDebeCambiarClave(), u.getUltimoAcceso(), lista);
    }

    private Usuario buscar(Long id) {
        return usuarios.findById(id).orElseThrow(() -> ApiException.noEncontrado("Usuario"));
    }

    private Empresa empresa(Long id) {
        return empresas.findById(id).orElseThrow(() -> ApiException.invalido("La empresa " + id + " no existe"));
    }
}
