package pe.facturacion.catalogo.dominio;

import org.junit.jupiter.api.Test;
import pe.facturacion.common.error.ReglaNegocioException;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidadorImagenTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16};
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0};
    static final byte[] WEBP = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8'};

    @Test
    void detectaElTipoPorLaFirmaNoPorElNombre() {
        assertThat(ValidadorImagen.validar("foto.png", JPEG).tipoMime()).isEqualTo("image/jpeg");
        assertThat(ValidadorImagen.validar("foto.jpg", PNG).tipoMime()).isEqualTo("image/png");
        assertThat(ValidadorImagen.validar("foto", WEBP).tipoMime()).isEqualTo("image/webp");
    }

    @Test
    void rechazaUnPdfRenombradoAJpg() {
        byte[] pdf = "%PDF-1.7 contenido".getBytes(StandardCharsets.US_ASCII);
        assertThatThrownBy(() -> ValidadorImagen.validar("factura.jpg", pdf))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("JPEG, PNG o WebP");
        assertThatThrownBy(() -> ValidadorImagen.validar("corta.png", new byte[]{(byte) 0x89, 'P'}))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void rechazaArchivosDeMasDe2MbOVacios() {
        byte[] grande = new byte[3 * 1024 * 1024];
        System.arraycopy(PNG, 0, grande, 0, PNG.length);
        assertThatThrownBy(() -> ValidadorImagen.validar("grande.png", grande)).hasMessageContaining("2 MB");
        assertThatThrownBy(() -> ValidadorImagen.validar("vacia.png", new byte[0])).hasMessageContaining("vacía");
        assertThatThrownBy(() -> ValidadorImagen.validar("nula.png", null)).hasMessageContaining("vacía");
    }

    @Test
    void limpiaElNombreYCalculaLaHuella() {
        ImagenValidada v = ValidadorImagen.validar("C:\\fotos\\..\\gaseosa\u0007.png", PNG);
        assertThat(v.nombreArchivo()).isEqualTo("gaseosa.png");
        assertThat(v.sha256()).hasSize(64).isEqualTo(ValidadorImagen.validar("otra.png", PNG).sha256());
        assertThat(ValidadorImagen.validar(null, PNG).nombreArchivo()).isEqualTo("imagen");
        assertThat(ValidadorImagen.validar("x".repeat(250) + ".png", PNG).nombreArchivo()).hasSize(200).endsWith(".png");
    }
}
