package pe.facturacion.tesoreria.dominio;

import pe.facturacion.common.dominio.TipoDocumento;

/**
 * El cliente o proveedor de una cuenta, copiado del comprobante.
 *
 * @param id null en una venta a clientes varios
 * @param documento null en una venta a clientes varios sin documento
 */
public record TerceroCuenta(Long id, TipoDocumento tipoDocumento, String documento, String nombre) {

    public TerceroCuenta {
        if (nombre == null || nombre.isBlank()) throw new IllegalArgumentException("Falta el nombre del tercero");
    }

    /** Dos cuentas son del mismo cliente o proveedor si tienen el mismo documento. */
    public boolean mismoQue(TerceroCuenta otro) {
        return documento != null && documento.equals(otro.documento) && tipoDocumento == otro.tipoDocumento;
    }
}
