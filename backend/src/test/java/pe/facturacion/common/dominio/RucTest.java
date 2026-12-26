package pe.facturacion.common.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.common.error.ReglaNegocioException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RucTest {

    @Test
    void aceptaUnRucValidoYQuitaEspacios() {
        Ruc r = Ruc.de(" 20131312955 ");
        assertThat(r.numero()).isEqualTo("20131312955");
        assertThat(r).hasToString("20131312955");
    }

    @Test
    void rechazaDigitoVerificadorIncorrectoOVacio() {
        assertThatThrownBy(() -> Ruc.de("20131312956")).isInstanceOf(ReglaNegocioException.class)
                .hasMessage("El RUC no es válido");
        assertThatThrownBy(() -> Ruc.de(null)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void dosRucIgualesSonIguales() {
        assertThat(Ruc.de("20131312955")).isEqualTo(Ruc.de("20131312955"))
                .hasSameHashCodeAs(Ruc.de("20131312955"))
                .isNotEqualTo(Ruc.de("20100070970"));
    }

    @Test
    void textos() {
        assertThat(Textos.limpio("  ")).isNull();
        assertThat(Textos.limpio(" a ")).isEqualTo("a");
        assertThat(Textos.patronBusqueda(" ANA ")).isEqualTo("%ana%");
        assertThat(Textos.patronBusqueda("")).isNull();
        assertThatThrownBy(() -> Textos.obligatorio(" ", "Falta")).hasMessage("Falta");
    }
}
