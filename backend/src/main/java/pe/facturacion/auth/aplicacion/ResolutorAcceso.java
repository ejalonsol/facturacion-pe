package pe.facturacion.auth.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.common.seguridad.UsuarioActual;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.usuario.aplicacion.CuentaService;
import pe.facturacion.usuario.dominio.Usuario;

import java.util.Optional;

/**
 * Decide quién hace la petición a partir del access token y de la empresa pedida.
 * El filtro HTTP solo lee las cabeceras y aplica el resultado.
 */
@Component
public class ResolutorAcceso {

    public sealed interface Resultado permits Anonimo, Autenticado, SinAccesoAEmpresa {}

    /** Token ausente, inválido o de un usuario desactivado: las rutas protegidas responderán 401. */
    public record Anonimo() implements Resultado {}

    public record Autenticado(UsuarioActual usuario) implements Resultado {}

    public record SinAccesoAEmpresa() implements Resultado {}

    private final JwtService jwt;
    private final CuentaService cuentas;
    private final ConsultaEmpresas empresas;

    public ResolutorAcceso(JwtService jwt, CuentaService cuentas, ConsultaEmpresas empresas) {
        this.jwt = jwt;
        this.cuentas = cuentas;
        this.empresas = empresas;
    }

    /** @param empresaId empresa activa pedida, o null si la petición no indica ninguna */
    public Resultado resolver(String token, Long empresaId) {
        Optional<Usuario> usuario = jwt.validar(token).flatMap(cuentas::activo);
        if (usuario.isEmpty()) return new Anonimo();
        Usuario u = usuario.get();

        Rol rol = null;
        if (empresaId != null) {
            Optional<Rol> propio = cuentas.rolEn(u.getId(), empresaId);
            if (propio.isPresent()) {
                rol = propio.get();
            } else if (u.isSuperadmin() && empresas.existe(empresaId)) {
                rol = Rol.ADMIN; // el superadministrador administra cualquier empresa
            } else {
                return new SinAccesoAEmpresa();
            }
        }
        return new Autenticado(new UsuarioActual(u.getId(), u.getEmail(), u.getNombre(), u.isSuperadmin(),
                empresaId, rol));
    }
}
