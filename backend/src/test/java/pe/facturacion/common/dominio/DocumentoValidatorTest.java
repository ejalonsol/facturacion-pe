package pe.facturacion.common.dominio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentoValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {"20131312955", "20100070970"})
    void rucValidos(String ruc) {
        assertThat(DocumentoValidator.rucValido(ruc)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"20131312956", "2013131295", "201313129551", "30131312955", "abcdefghijk", ""})
    void rucInvalidos(String ruc) {
        assertThat(DocumentoValidator.rucValido(ruc)).isFalse();
    }

    @Test
    void rucNulo() {
        assertThat(DocumentoValidator.rucValido(null)).isFalse();
    }

    @Test
    void dni() {
        assertThat(DocumentoValidator.dniValido("12345678")).isTrue();
        assertThat(DocumentoValidator.dniValido("1234567")).isFalse();
        assertThat(DocumentoValidator.dniValido("1234567a")).isFalse();
    }
}
