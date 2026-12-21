package pe.facturacion.usuario;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class UsuarioDtos {

    private UsuarioDtos() {}

    public record AccesoRequest(@NotNull Long empresaId, @NotNull(message = "Elige un rol") Rol rol) {}

    /**
     * Alta y edición. En la edición, password vacío deja la contraseña como está.
     * accesos: lista completa de empresas y roles (un ADMIN solo puede tocar la empresa activa).
     */
    public record UsuarioRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 150) String nombre,
            @NotBlank(message = "El email es obligatorio") @Email(message = "Email no válido") @Size(max = 150) String email,
            @Size(max = 72, message = "Máximo 72 caracteres") String password,
            Boolean activo,
            Boolean superadmin,
            @Valid List<AccesoRequest> accesos) {}

    public record AccesoDto(Long empresaId, String ruc, String razonSocial, Rol rol) {}

    public record UsuarioDto(Long id, String nombre, String email, boolean superadmin, boolean activo,
                             boolean debeCambiarClave, LocalDateTime ultimoAcceso, List<AccesoDto> accesos) {}
}
