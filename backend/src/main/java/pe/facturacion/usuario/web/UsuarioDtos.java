package pe.facturacion.usuario.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.usuario.aplicacion.AccesoDetalle;
import pe.facturacion.usuario.aplicacion.DatosUsuario;
import pe.facturacion.usuario.aplicacion.UsuarioDetalle;
import pe.facturacion.usuario.dominio.Usuario;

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
            @Valid List<AccesoRequest> accesos,
            Long version) {

        DatosUsuario datos() {
            List<DatosUsuario.AsignacionRol> lista = accesos == null ? null : accesos.stream()
                    .map(a -> a == null ? null : new DatosUsuario.AsignacionRol(a.empresaId(), a.rol()))
                    .toList();
            return new DatosUsuario(nombre, email, password, activo, superadmin, lista, version);
        }
    }

    public record AccesoDto(Long empresaId, String ruc, String razonSocial, Rol rol) {

        static AccesoDto of(AccesoDetalle a) {
            return new AccesoDto(a.empresaId(), a.ruc(), a.razonSocial(), a.rol());
        }
    }

    public record UsuarioDto(Long id, String nombre, String email, boolean superadmin, boolean activo,
                             boolean debeCambiarClave, LocalDateTime ultimoAcceso, List<AccesoDto> accesos,
                             long version) {

        static UsuarioDto of(UsuarioDetalle d) {
            Usuario u = d.usuario();
            return new UsuarioDto(u.getId(), u.getNombre(), u.getEmail(), u.isSuperadmin(), u.isActivo(),
                    u.isDebeCambiarClave(), u.getUltimoAcceso(), d.accesos().stream().map(AccesoDto::of).toList(),
                    u.getVersion());
        }
    }
}
