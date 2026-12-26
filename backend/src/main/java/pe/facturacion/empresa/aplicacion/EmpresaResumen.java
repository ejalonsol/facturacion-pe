package pe.facturacion.empresa.aplicacion;

/** Lo que otros módulos necesitan saber de una empresa. */
public record EmpresaResumen(Long id, String ruc, String razonSocial, String nombreComercial, boolean activa) {}
