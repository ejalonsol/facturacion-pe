package pe.facturacion.empresa.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.ImagenValidada;
import pe.facturacion.common.error.ReglaNegocioException;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Logo de la empresa para el PDF de sus comprobantes. Va en su propia tabla para no leer el binario
 * cada vez que se carga la empresa. Solo JPEG o PNG: son los formatos que el PDF puede incrustar.
 */
@Entity
@Table(name = "empresa_logo")
public class LogoEmpresa {

    private static final Set<String> FORMATOS_PDF = Set.of("image/jpeg", "image/png");

    @Id
    @Column(name = "empresa_id")
    private Long empresaId;

    @Column(name = "tipo_mime", nullable = false, length = 50)
    private String tipoMime;

    @Column(name = "tamano_bytes", nullable = false)
    private int tamanoBytes;

    @Column(nullable = false, columnDefinition = "char(64)")
    private String sha256;

    @Column(nullable = false, columnDefinition = "mediumblob")
    private byte[] contenido;

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    protected LogoEmpresa() {}

    public static LogoEmpresa de(Long empresaId, ImagenValidada imagen, LocalDateTime ahora) {
        LogoEmpresa l = new LogoEmpresa();
        l.empresaId = empresaId;
        l.reemplazar(imagen, ahora);
        return l;
    }

    public void reemplazar(ImagenValidada imagen, LocalDateTime ahora) {
        if (!FORMATOS_PDF.contains(imagen.tipoMime())) {
            throw new ReglaNegocioException("El logo debe ser JPEG o PNG para poder ponerlo en el PDF");
        }
        tipoMime = imagen.tipoMime();
        tamanoBytes = imagen.contenido().length;
        sha256 = imagen.sha256();
        contenido = imagen.contenido();
        actualizadoEn = ahora;
    }

    public Long getEmpresaId() { return empresaId; }
    public String getTipoMime() { return tipoMime; }
    public String getSha256() { return sha256; }
    public byte[] getContenido() { return contenido; }
}
