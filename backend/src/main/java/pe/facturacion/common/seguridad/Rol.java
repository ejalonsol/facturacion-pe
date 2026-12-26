package pe.facturacion.common.seguridad;

/** Rol de un usuario dentro de una empresa. */
public enum Rol {
    /** Gestiona la empresa y sus usuarios, y tiene acceso a todo. */
    ADMIN,
    /** Ventas, cotizaciones y clientes. */
    VENDEDOR,
    /** Compras, inventario, almacenes y productos. */
    ALMACEN,
    /** Consulta de comprobantes, cobros, pagos e informes. */
    CONTADOR
}
