package pe.facturacion.catalogo.web;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.catalogo.dominio.Categoria;
import pe.facturacion.catalogo.dominio.CodigoDetraccion;
import pe.facturacion.catalogo.dominio.DatosProducto;
import pe.facturacion.catalogo.dominio.UnidadMedida;
import pe.facturacion.common.dominio.CodigoSunat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class CatalogoDtos {

    private CatalogoDtos() {}

    public record CategoriaRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 100) String nombre,
            @Size(max = 300) String descripcion,
            Boolean activo,
            Long version) {}

    public record CategoriaDto(Long id, String nombre, String descripcion, boolean activo, LocalDateTime creadoEn,
                               long version) {
        static CategoriaDto of(Categoria c) {
            return new CategoriaDto(c.getId(), c.getNombre(), c.getDescripcion(), c.isActivo(), c.getCreadoEn(),
                    c.getVersion());
        }
    }

    /** Alta y edición de producto. Los catálogos viajan con su código SUNAT. */
    public record ProductoRequest(
            @NotBlank(message = "El código es obligatorio") @Size(max = 30) String codigo,
            @NotBlank(message = "La descripción es obligatoria") @Size(max = 250) String descripcion,
            Long categoriaId,
            @NotBlank(message = "Indica la unidad") String unidad,
            @NotBlank(message = "Indica la afectación del IGV") String afectacion,
            boolean controlaStock,
            @DecimalMin(value = "0", message = "El stock mínimo no puede ser negativo")
            @Digits(integer = 10, fraction = 4, message = "Stock mínimo fuera de rango") BigDecimal stockMinimo,
            String detraccion,
            Boolean activo,
            Long version) {

        DatosProducto datos() {
            return new DatosProducto(codigo, descripcion,
                    CodigoSunat.deCodigo(UnidadMedida.class, unidad),
                    CodigoSunat.deCodigo(AfectacionIgv.class, afectacion),
                    controlaStock, stockMinimo,
                    detraccion == null || detraccion.isBlank() ? null : CodigoSunat.deCodigo(CodigoDetraccion.class, detraccion));
        }
    }

    public record OrdenImagenesRequest(@NotEmpty(message = "Indica el orden") List<Long> ids) {}

    public record OpcionDto(String codigo, String descripcion) {}

    public record CatalogosProductoDto(List<OpcionDto> unidades, List<OpcionDto> afectaciones,
                                       List<OpcionDto> detracciones, List<String> columnasCsv) {}

    static <E extends Enum<E> & CodigoSunat> List<OpcionDto> opciones(Class<E> tipo) {
        return java.util.Arrays.stream(tipo.getEnumConstants()).map(e -> new OpcionDto(e.codigo(), e.descripcion())).toList();
    }
}
