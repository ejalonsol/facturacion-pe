package pe.facturacion.auth.aplicacion;

import pe.facturacion.common.seguridad.Rol;

import java.util.List;

/** Lo que recibe el cliente al iniciar o renovar sesión. */
public final class ModelosSesion {

    private ModelosSesion() {}

    public record UsuarioSesion(Long id, String nombre, String email, boolean superadmin, boolean debeCambiarClave) {}

    public record EmpresaAcceso(Long id, String ruc, String razonSocial, String nombreComercial, Rol rol) {}

    /** El access token y lo que la interfaz necesita para arrancar. */
    public record Sesion(String accessToken, long expiraEnSegundos, UsuarioSesion usuario,
                         List<EmpresaAcceso> empresas) {}

    /** Resultado de iniciar o renovar sesión: la sesión para el cliente y el refresh token para la cookie. */
    public record Emision(Sesion sesion, String refreshToken) {}
}
