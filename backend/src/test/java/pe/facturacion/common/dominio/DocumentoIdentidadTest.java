package pe.facturacion.common.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.common.seguridad.UsuarioActual;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentoIdentidadTest {

    @Test
    void validaSegunElTipo() {
        assertThat(DocumentoIdentidad.de(TipoDocumento.DNI, " 12345678 ").numero()).isEqualTo("12345678");
        assertThat(DocumentoIdentidad.de(TipoDocumento.RUC, "20131312955").esRuc()).isTrue();
        assertThat(DocumentoIdentidad.de(TipoDocumento.PASAPORTE, "ab12345").numero()).isEqualTo("AB12345");
        assertThat(DocumentoIdentidad.de(TipoDocumento.CARNET_EXTRANJERIA, "001234567").esRuc()).isFalse();

        assertThatThrownBy(() -> DocumentoIdentidad.de(TipoDocumento.DNI, "1234567"))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("8 dígitos");
        assertThatThrownBy(() -> DocumentoIdentidad.de(TipoDocumento.RUC, "20131312956"))
                .hasMessageContaining("RUC");
        assertThatThrownBy(() -> DocumentoIdentidad.de(TipoDocumento.PASAPORTE, "AB-1"))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> DocumentoIdentidad.de(null, "12345678")).hasMessageContaining("tipo");
        assertThatThrownBy(() -> DocumentoIdentidad.de(TipoDocumento.DNI, null)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void igualdadPorTipoYNumero() {
        var a = DocumentoIdentidad.de(TipoDocumento.DNI, "12345678");
        assertThat(a).isEqualTo(DocumentoIdentidad.de(TipoDocumento.DNI, "12345678"))
                .hasSameHashCodeAs(DocumentoIdentidad.de(TipoDocumento.DNI, "12345678"))
                .isNotEqualTo(DocumentoIdentidad.de(TipoDocumento.CARNET_EXTRANJERIA, "12345678"));
        assertThat(a.toString()).isEqualTo("DNI 12345678");
        assertThat(a.tipo()).isEqualTo(TipoDocumento.DNI);
    }

    @Test
    void codigosSunatSeGuardanYLeenPorSuCodigo() {
        var conversor = new TipoDocumento.Conversor();
        assertThat(conversor.convertToDatabaseColumn(TipoDocumento.RUC)).isEqualTo("6");
        assertThat(conversor.convertToEntityAttribute("1")).isEqualTo(TipoDocumento.DNI);
        assertThat(conversor.convertToDatabaseColumn(null)).isNull();
        assertThat(conversor.convertToEntityAttribute(null)).isNull();
        assertThatThrownBy(() -> CodigoSunat.deCodigo(TipoDocumento.class, "9")).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void permisosPorRol() {
        var vendedor = new UsuarioActual(1L, "v@x.pe", "V", false, 1L, Rol.VENDEDOR);
        assertThat(vendedor.puede(Rol.VENDEDOR, Rol.CONTADOR)).isTrue();
        assertThat(vendedor.puede(Rol.ALMACEN)).isFalse();
        assertThat(new UsuarioActual(1L, "a@x.pe", "A", false, 1L, Rol.ADMIN).puede(Rol.ALMACEN)).isTrue();
        assertThat(new UsuarioActual(1L, "s@x.pe", "S", true, null, null).puede(Rol.ALMACEN)).isTrue();
        assertThat(new UsuarioActual(1L, "n@x.pe", "N", false, null, null).puede(Rol.ALMACEN)).isFalse();
    }
}
