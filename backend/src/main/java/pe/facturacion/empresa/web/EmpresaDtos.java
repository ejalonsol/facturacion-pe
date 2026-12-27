package pe.facturacion.empresa.web;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import pe.facturacion.empresa.dominio.DatosEmpresa;
import pe.facturacion.empresa.dominio.Empresa;

import java.math.BigDecimal;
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
            @Pattern(regexp = "^$|[0-9-]{1,20}", message = "Solo dígitos y guiones") String cuentaDetracciones,
            @DecimalMin(value = "0", message = "El margen no puede ser negativo")
            @DecimalMax(value = "1000", message = "El margen va hasta 1000 %")
            @Digits(integer = 4, fraction = 2, message = "Máximo 2 decimales") BigDecimal margenVenta,
            @Min(value = 0, message = "Los días van de 0 a 30") @Max(value = 30, message = "Los días van de 0 a 30")
            Integer diasEmisionAtrasada,
            Boolean activo,
            Long version) {

        DatosEmpresa datos() {
            return new DatosEmpresa(razonSocial, nombreComercial, direccion, ubigeo, email, telefono, cuentaDetracciones, margenVenta,
                    diasEmisionAtrasada);
        }
    }

    /** tieneLogo: si la empresa subió un logo para el PDF de sus comprobantes. */
    public record EmpresaDto(Long id, String ruc, String razonSocial, String nombreComercial, String direccion,
                             String ubigeo, String email, String telefono, String cuentaDetracciones, BigDecimal margenVenta,
                             int diasEmisionAtrasada, boolean tieneLogo, boolean activo,
                             LocalDateTime creadoEn, long version) {

        static EmpresaDto of(Empresa e, boolean tieneLogo) {
            return new EmpresaDto(e.getId(), e.getRuc().numero(), e.getRazonSocial(), e.getNombreComercial(),
                    e.getDireccion(), e.getUbigeo(), e.getEmail(), e.getTelefono(), e.getCuentaDetracciones(), e.getMargenVenta(),
                    e.getDiasEmisionAtrasada(), tieneLogo, e.isActivo(), e.getCreadoEn(),
                    e.getVersion());
        }
    }
}
