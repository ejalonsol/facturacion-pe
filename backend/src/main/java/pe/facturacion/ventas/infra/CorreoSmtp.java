package pe.facturacion.ventas.infra;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import pe.facturacion.ventas.dominio.EnviadorCorreo;

/**
 * Adaptador SMTP. Spring crea el {@link JavaMailSender} solo si {@code spring.mail.host} está configurado
 * (en application-local.yml); sin él, cada envío falla con un aviso claro y queda pendiente.
 */
@Component
public class CorreoSmtp implements EnviadorCorreo {

    private final ObjectProvider<JavaMailSender> servidor;
    private final String remitente;

    public CorreoSmtp(ObjectProvider<JavaMailSender> servidor,
                      @Value("${app.correo.remitente:${spring.mail.username:}}") String remitente) {
        this.servidor = servidor;
        this.remitente = remitente;
    }

    @Override
    public boolean configurado() {
        return servidor.getIfAvailable() != null;
    }

    @Override
    public void enviar(Correo c) {
        JavaMailSender s = servidor.getIfAvailable();
        if (s == null) {
            throw new IllegalStateException("El servidor de correo no está configurado (spring.mail en application-local.yml)");
        }
        try {
            MimeMessage m = s.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(m, true, "UTF-8");
            h.setTo(c.para());
            if (remitente != null && !remitente.isBlank()) h.setFrom(remitente);
            if (c.responderA() != null && !c.responderA().isBlank()) h.setReplyTo(c.responderA());
            h.setSubject(c.asunto());
            h.setText(c.texto());
            h.addAttachment(c.nombreAdjunto(), new ByteArrayResource(c.adjunto()), "application/pdf");
            s.send(m);
        } catch (MessagingException e) {
            throw new IllegalStateException("No se pudo armar el correo: " + e.getMessage(), e);
        }
    }
}
