package pe.facturacion.ventas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ReglaNegocioException;

import java.time.LocalDateTime;
import java.util.regex.Pattern;

/**
 * Envío de un comprobante por correo. Se registra en la transacción de la emisión y se intenta después
 * del commit; si falla, queda pendiente con el error para reenviarlo. La emisión nunca depende del correo.
 */
@Entity
@Table(name = "envio_correo")
public class EnvioCorreo extends EntidadDeEmpresa {

    public enum Estado { PENDIENTE, ENVIADO }

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    @Column(name = "comprobante_id", nullable = false)
    private Long comprobanteId;

    @Column(nullable = false, length = 150)
    private String destinatario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Estado estado;

    @Column(nullable = false)
    private int intentos;

    @Column(name = "ultimo_error", length = 500)
    private String ultimoError;

    @Column(name = "enviado_en")
    private LocalDateTime enviadoEn;

    protected EnvioCorreo() {}

    public static EnvioCorreo programar(Long comprobanteId, String destinatario) {
        String d = Textos.obligatorio(destinatario, "Indica el correo del destinatario");
        if (d.length() > 150 || !EMAIL.matcher(d).matches()) throw new ReglaNegocioException("El correo «" + d + "» no es válido");
        EnvioCorreo e = new EnvioCorreo();
        e.comprobanteId = comprobanteId;
        e.destinatario = d;
        e.estado = Estado.PENDIENTE;
        return e;
    }

    public void enviado(LocalDateTime ahora) {
        intentos++;
        estado = Estado.ENVIADO;
        enviadoEn = ahora;
        ultimoError = null;
    }

    public void fallo(String error) {
        intentos++;
        String e = error == null || error.isBlank() ? "Error desconocido" : error.strip();
        ultimoError = e.length() > 500 ? e.substring(0, 500) : e;
    }

    public Long getComprobanteId() { return comprobanteId; }
    public String getDestinatario() { return destinatario; }
    public Estado getEstado() { return estado; }
    public int getIntentos() { return intentos; }
    public String getUltimoError() { return ultimoError; }
    public LocalDateTime getEnviadoEn() { return enviadoEn; }
}
