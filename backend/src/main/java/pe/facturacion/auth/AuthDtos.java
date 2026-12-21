package pe.facturacion.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import pe.facturacion.usuario.Rol;

import java.util.List;

public final class AuthDtos {

    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank(message = "Ingresa tu email") @Email(message = "Email no válido") String email,
            @NotBlank(message = "Ingresa tu contraseña") String password) {}

    public record CambiarClaveRequest(
            @NotBlank(message = "Ingresa tu contraseña actual") String actual,
            @NotBlank @Size(min = 8, max = 72, message = "Debe tener entre 8 y 72 caracteres") String nueva) {}

    public record UsuarioSesion(Long id, String nombre, String email, boolean superadmin, boolean debeCambiarClave) {}

    public record EmpresaAcceso(Long id, String ruc, String razonSocial, String nombreComercial, Rol rol) {}

    /** Respuesta de login y de refresh: el access token y lo que la interfaz necesita para arrancar. */
    public record Sesion(String accessToken, long expiraEnSegundos, UsuarioSesion usuario, List<EmpresaAcceso> empresas) {}
}
