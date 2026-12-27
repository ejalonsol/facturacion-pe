package pe.facturacion.empresa.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.common.dominio.Ruc;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmpresaTest {

    @Test
    void registraConDatosNormalizados() {
        Empresa e = Empresa.registrar(Ruc.de("20131312955"),
                new DatosEmpresa("  Andina SAC ", "", " Av. Lima 1 ", "150101", null, " ", null, null, null));
        assertThat(e.getRazonSocial()).isEqualTo("Andina SAC");
        assertThat(e.getNombreComercial()).isNull();
        assertThat(e.getDireccion()).isEqualTo("Av. Lima 1");
        assertThat(e.getUbigeo()).isEqualTo("150101");
        assertThat(e.getTelefono()).isNull();
        assertThat(e.getMargenVenta()).as("margen por defecto").isEqualByComparingTo("40");
        assertThat(e.isActivo()).isTrue();
    }

    @Test
    void validaElMargenDeVenta() {
        assertThatThrownBy(() -> new DatosEmpresa("A", null, null, null, null, null, null, new BigDecimal("-1"), null))
                .hasMessageContaining("0 a 1000");
        assertThatThrownBy(() -> new DatosEmpresa("A", null, null, null, null, null, null, new BigDecimal("1000.01"), null))
                .hasMessageContaining("0 a 1000");
        assertThatThrownBy(() -> new DatosEmpresa("A", null, null, null, null, null, null, new BigDecimal("40.125"), null))
                .hasMessageContaining("2 decimales");
        assertThat(new DatosEmpresa("A", null, null, null, null, null, null, new BigDecimal("0"), null).margenVenta()).isZero();
    }

    @Test
    void validaRazonSocialYUbigeo() {
        assertThatThrownBy(() -> new DatosEmpresa(" ", null, null, null, null, null, null, null, null))
                .isInstanceOf(ReglaNegocioException.class).hasMessage("La razón social es obligatoria");
        assertThatThrownBy(() -> new DatosEmpresa("A", null, null, "1501", null, null, null, null, null))
                .isInstanceOf(ReglaNegocioException.class).hasMessage("El ubigeo tiene 6 dígitos");
    }

    @Test
    void cambiaRucEstadoYDatos() {
        Empresa e = Empresa.registrar(Ruc.de("20131312955"), new DatosEmpresa("A", null, null, null, null, null, null, null, null));
        e.cambiarRuc(Ruc.de("20100070970"));
        e.desactivar();
        e.actualizarDatos(new DatosEmpresa("B", "Bodega B", null, null, "b@b.pe", "999", "00-123-456789", new BigDecimal("35.5"), null));
        assertThat(e.getRuc().numero()).isEqualTo("20100070970");
        assertThat(e.isActivo()).isFalse();
        assertThat(e.getNombreComercial()).isEqualTo("Bodega B");
        assertThat(e.getEmail()).isEqualTo("b@b.pe");
        assertThat(e.getMargenVenta()).isEqualByComparingTo("35.5");
        e.activar();
        assertThat(e.isActivo()).isTrue();
    }

    @Test
    void compruebaLaVersionQueEditoElCliente() {
        Empresa e = Empresa.registrar(Ruc.de("20131312955"), new DatosEmpresa("A", null, null, null, null, null, null, null, null));
        assertThatCode(() -> e.comprobarVersion(null)).doesNotThrowAnyException();
        assertThatCode(() -> e.comprobarVersion(0L)).doesNotThrowAnyException();
        assertThatThrownBy(() -> e.comprobarVersion(3L)).isInstanceOf(ConflictoException.class);
    }
}
