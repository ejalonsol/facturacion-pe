package pe.facturacion.usuario.dominio;

/**
 * Evento de dominio: el usuario fue desactivado o alguien le restableció la contraseña,
 * así que sus sesiones abiertas dejan de valer. Lo atiende el módulo de sesión
 * en la misma transacción, sin que este módulo dependa de él.
 */
public record CredencialesRevocadas(Long usuarioId) {}
