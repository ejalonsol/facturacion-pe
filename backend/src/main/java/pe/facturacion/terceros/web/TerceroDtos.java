package pe.facturacion.terceros.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import pe.facturacion.common.dominio.CodigoSunat;
import pe.facturacion.common.dominio.DocumentoIdentidad;
import pe.facturacion.common.dominio.TipoDocumento;
import pe.facturacion.terceros.dominio.DatosTercero;
import pe.facturacion.terceros.dominio.Tercero;

import java.time.LocalDateTime;

public final class TerceroDtos {

    private TerceroDtos() {}

    /** Alta y edición de cliente o proveedor. tipoDocumento es el código del catálogo 06 (1, 4, 6 o 7). */
    public record TerceroRequest(
            @NotBlank(message = "Indica el tipo de documento") String tipoDocumento,
            @NotBlank(message = "El número de documento es obligatorio") @Size(max = 15) String numeroDocumento,
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 200) String nombre,
            @Size(max = 300) String direccion,
            @Email(message = "Email no válido") @Size(max = 150) String email,
            @Size(max = 30) String telefono,
            Boolean activo,
            Long version) {

        DocumentoIdentidad documento() {
            return DocumentoIdentidad.de(CodigoSunat.deCodigo(TipoDocumento.class, tipoDocumento), numeroDocumento);
        }

        DatosTercero datos() {
            return new DatosTercero(nombre, direccion, email, telefono);
        }
    }

    public record TerceroDto(Long id, String tipoDocumento, String numeroDocumento, String nombre, String direccion,
                             String email, String telefono, boolean activo, LocalDateTime creadoEn, long version) {
        static TerceroDto of(Tercero t) {
            return new TerceroDto(t.getId(), t.getDocumento().tipo().codigo(), t.getDocumento().numero(), t.getNombre(),
                    t.getDireccion(), t.getEmail(), t.getTelefono(), t.isActivo(), t.getCreadoEn(), t.getVersion());
        }
    }

    public record OpcionDto(String codigo, String descripcion) {}
}
