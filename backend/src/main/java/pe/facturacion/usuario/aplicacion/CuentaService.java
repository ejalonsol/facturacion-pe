package pe.facturacion.usuario.aplicacion;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.error.NoAutenticadoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.aplicacion.EmpresaResumen;
import pe.facturacion.usuario.dominio.Usuario;
import pe.facturacion.usuario.dominio.UsuarioEmpresa;
import pe.facturacion.usuario.infra.UsuarioEmpresaRepository;
import pe.facturacion.usuario.infra.UsuarioRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * API pública del módulo para el inicio de sesión: credenciales, accesos y la cuenta propia.
 * El módulo de sesión la usa en lugar de los repositorios de usuarios.
 */
@Service
public class CuentaService {

    private final UsuarioRepository usuarios;
    private final UsuarioEmpresaRepository accesos;
    private final ConsultaEmpresas empresas;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public CuentaService(UsuarioRepository usuarios, UsuarioEmpresaRepository accesos, ConsultaEmpresas empresas,
                         PasswordEncoder encoder, Clock clock) {
        this.usuarios = usuarios;
        this.accesos = accesos;
        this.empresas = empresas;
        this.encoder = encoder;
        this.clock = clock;
    }

    /** El usuario si el email existe y la contraseña coincide, esté activo o no. */
    @Transactional(readOnly = true)
    public Optional<Usuario> verificarCredenciales(String email, String clave) {
        if (email == null || clave == null) return Optional.empty();
        return usuarios.findByEmailIgnoreCase(email.trim()).filter(u -> encoder.matches(clave, u.getPasswordHash()));
    }

    @Transactional(readOnly = true)
    public Optional<Usuario> activo(Long id) {
        return usuarios.findById(id).filter(Usuario::isActivo);
    }

    @Transactional
    public void registrarAcceso(Long usuarioId) {
        usuarios.findById(usuarioId).ifPresent(u -> u.registrarAcceso(LocalDateTime.now(clock)));
    }

    /** Rol del usuario en esa empresa, si tiene acceso y la empresa está activa. */
    @Transactional(readOnly = true)
    public Optional<Rol> rolEn(Long usuarioId, Long empresaId) {
        return accesos.findByUsuarioIdAndEmpresaId(usuarioId, empresaId)
                .filter(ue -> empresas.estaActiva(empresaId))
                .map(UsuarioEmpresa::getRol);
    }

    /** Empresas activas a las que puede entrar; el superadministrador entra a todas como ADMIN. */
    @Transactional(readOnly = true)
    public List<AccesoDetalle> empresasDisponibles(Usuario u) {
        if (u.isSuperadmin()) {
            return empresas.activas().stream().map(e -> AccesoDetalle.de(e, Rol.ADMIN)).toList();
        }
        List<UsuarioEmpresa> propios = accesos.findByUsuarioId(u.getId());
        Map<Long, EmpresaResumen> resumenes = empresas.resumenes(
                propios.stream().map(UsuarioEmpresa::getEmpresaId).toList());
        return propios.stream()
                .filter(ue -> resumenes.containsKey(ue.getEmpresaId()) && resumenes.get(ue.getEmpresaId()).activa())
                .map(ue -> AccesoDetalle.de(resumenes.get(ue.getEmpresaId()), ue.getRol()))
                .sorted(AccesoDetalle.POR_RAZON_SOCIAL)
                .toList();
    }

    @Transactional
    public void cambiarClave(Long usuarioId, String actual, String nueva) {
        Usuario u = usuarios.findById(usuarioId).orElseThrow(() -> new NoAutenticadoException("Sesión no válida"));
        if (!encoder.matches(actual, u.getPasswordHash())) {
            throw new ReglaNegocioException("La contraseña actual no es correcta");
        }
        Usuario.validarClave(nueva);
        if (encoder.matches(nueva, u.getPasswordHash())) {
            throw new ReglaNegocioException("La nueva contraseña debe ser distinta de la actual");
        }
        u.cambiarClave(encoder.encode(nueva));
    }
}
