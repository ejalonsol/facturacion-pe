package pe.facturacion.ventas.dominio;

/** Puerto: envía un correo con un adjunto. Falla con una excepción si no puede. */
public interface EnviadorCorreo {

    record Correo(String para, String asunto, String texto, String responderA, String nombreAdjunto, byte[] adjunto) {}

    /** Si el servidor de correo está configurado; sin él, los envíos quedan pendientes. */
    boolean configurado();

    void enviar(Correo correo);
}
