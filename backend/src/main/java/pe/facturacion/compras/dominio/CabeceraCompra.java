package pe.facturacion.compras.dominio;

import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Datos de cabecera de un comprobante de compra, ya validados.
 *
 * @param tipoCambio soles por dólar (venta del día); 1 en soles
 */
public record CabeceraCompra(Long proveedorId, String proveedorDocumento, String proveedorNombre,
                             TipoComprobanteCompra tipo, String serie, Integer numero, LocalDate fechaEmision,
                             Long almacenId, Moneda moneda, BigDecimal tipoCambio, String observacion) {

    public CabeceraCompra {
        if (proveedorId == null) throw new ReglaNegocioException("Indica el proveedor");
        if (tipo == null) throw new ReglaNegocioException("Indica el tipo de comprobante");
        serie = Textos.obligatorio(serie, "La serie es obligatoria").toUpperCase(Locale.ROOT);
        if (!serie.matches("[A-Z0-9]{4}")) throw new ReglaNegocioException("La serie tiene 4 letras o dígitos, por ejemplo F001");
        if (numero == null || numero < 1 || numero > 99_999_999) {
            throw new ReglaNegocioException("El número va de 1 a 99999999");
        }
        if (fechaEmision == null) throw new ReglaNegocioException("Indica la fecha de emisión");
        if (almacenId == null) throw new ReglaNegocioException("Indica el almacén de ingreso");
        if (moneda == null) moneda = Moneda.SOLES;
        if (moneda == Moneda.SOLES) tipoCambio = BigDecimal.ONE;
        if (tipoCambio == null || tipoCambio.signum() <= 0) throw new ReglaNegocioException("Falta el tipo de cambio");
        observacion = Textos.limpio(observacion);
        if (observacion != null && observacion.length() > 300) {
            throw new ReglaNegocioException("La observación tiene como máximo 300 caracteres");
        }
    }
}
