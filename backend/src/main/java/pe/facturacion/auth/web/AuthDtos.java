package pe.facturacion.auth.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank(message = "Ingresa tu email") @Email(message = "Email no válido") String email,
            @NotBlank(message = "Ingresa tu contraseña") String password) {}

    public record CambiarClaveRequest(
            @NotBlank(message = "Ingresa tu contraseña actual") String actual,
            @NotBlank @Size(min = 8, max = 72, message = "Debe tener entre 8 y 72 caracteres") String nueva) {}
}
