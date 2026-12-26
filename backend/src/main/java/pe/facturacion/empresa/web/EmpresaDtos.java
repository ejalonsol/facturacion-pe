package pe.facturacion.empresa.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import pe.facturacion.empresa.dominio.DatosEmpresa;
import pe.facturacion.empresa.dominio.Empresa;

import java.time.LocalDateTime;

public final class EmpresaDtos {

    private EmpresaDtos() {}

    /** Alta y edición. En la edición, version es la que se leyó al abrir el formulario. */
    public record EmpresaRequest(
            @NotBlank(message = "El RUC es obligatorio") @Pattern(regexp = "\\d{11}", message = "El RUC tiene 11 dígitos")
            String ruc,
            @NotBlank(message = "La razón social es obligatoria") @Size(max = 200) String razonSocial,
            @Size(max = 200) String nombreComercial,
            @Size(max = 300) String direccion,
            @Pattern(regexp = "^$|\\d{6}", message = "El ubigeo tiene 6 dígitos") String ubigeo,
            @Email(message = "Email no válido") @Size(max = 150) String email,
            @Size(max = 30) String telefono,
            Boolean activo,
            Long version) {

        DatosEmpresa datos() {
            return new DatosEmpresa(razonSocial, nombreComercial, direccion, ubigeo, email, telefono);
        }
    }

    public record EmpresaDto(Long id, String ruc, String razonSocial, String nombreComercial, String direccion,
                             String ubigeo, String email, String telefono, boolean activo,
                             LocalDateTime creadoEn, long version) {

        static EmpresaDto of(Empresa e) {
            return new EmpresaDto(e.getId(), e.getRuc().numero(), e.getRazonSocial(), e.getNombreComercial(),
                    e.getDireccion(), e.getUbigeo(), e.getEmail(), e.getTelefono(), e.isActivo(), e.getCreadoEn(),
                    e.getVersion());
        }
    }
}
