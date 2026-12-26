package pe.facturacion.usuario.aplicacion;

import pe.facturacion.usuario.dominio.Usuario;

import java.util.List;

/** Usuario con los accesos que quien consulta puede ver. */
public record UsuarioDetalle(Usuario usuario, List<AccesoDetalle> accesos) {}
