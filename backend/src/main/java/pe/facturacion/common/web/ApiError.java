package pe.facturacion.common.web;

import java.util.Map;

/** Cuerpo de las respuestas de error: un mensaje general y, si aplica, errores por campo. */
public record ApiError(int status, String mensaje, Map<String, String> errores) {}
