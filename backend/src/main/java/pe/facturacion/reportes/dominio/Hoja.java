package pe.facturacion.reportes.dominio;

import java.util.List;

/**
 * Una hoja de cálculo sin formato propio de ninguna librería: un título de varias líneas, las columnas con
 * su tipo, las filas y, opcionalmente, una fila de totales.
 *
 * @param totales del mismo largo que las columnas; null en las que no suman. null: sin fila de totales
 */
public record Hoja(String nombre, List<String> titulo, List<Columna> columnas, List<List<Object>> filas,
                   List<Object> totales) {

    public enum Tipo { TEXTO, FECHA, IMPORTE, TIPO_CAMBIO }

    public record Columna(String nombre, Tipo tipo, int ancho) {}

    public Hoja {
        for (List<Object> f : filas) {
            if (f.size() != columnas.size()) throw new IllegalArgumentException("Una fila no tiene todas las columnas");
        }
        if (totales != null && totales.size() != columnas.size()) {
            throw new IllegalArgumentException("Los totales no tienen todas las columnas");
        }
    }
}
