package pe.facturacion.ventas.dominio;

import java.util.List;

/**
 * Lo que se imprime de un comprobante o una cotización, ya con los textos y montos formateados.
 * El adaptador de PDF solo lo dibuja: no decide nada del negocio.
 *
 * @param logo     JPEG o PNG, o null
 * @param titulo   p. ej. «FACTURA»
 * @param numero   p. ej. «F001-00000012»
 * @param datos    cabecera: fecha, cliente, documento, moneda, forma de pago…
 * @param leyendas textos al pie: detracción, documento que modifica, observación
 */
public record DocumentoImprimible(Emisor emisor, byte[] logo, String titulo, String numero, List<Dato> datos,
                                  List<Fila> filas, List<Dato> totales, String importeEnLetras, List<Dato> cuotas,
                                  List<String> leyendas, boolean anulado) {

    public record Emisor(String ruc, String razonSocial, String nombreComercial, String direccion, String telefono,
                         String email) {}

    public record Dato(String etiqueta, String valor) {}

    public record Fila(String cantidad, String unidad, String codigo, String descripcion, String precioUnitario,
                       String importe) {}
}
