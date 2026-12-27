package pe.facturacion.catalogo.aplicacion;

import pe.facturacion.common.error.ReglaNegocioException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Lee un CSV en UTF-8 (con o sin BOM) separado por punto y coma, como lo guarda Excel en español,
 * o por comas. Admite campos entre comillas con separadores, saltos de línea y comillas dobladas.
 */
public final class LectorCsv {

    private LectorCsv() {}

    public static List<List<String>> leer(byte[] contenido) {
        String texto = new String(contenido, StandardCharsets.UTF_8);
        if (texto.startsWith("\uFEFF")) texto = texto.substring(1);
        char sep = separador(texto);

        List<List<String>> filas = new ArrayList<>();
        List<String> fila = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean comillas = false;
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (comillas) {
                if (c == '"' && i + 1 < texto.length() && texto.charAt(i + 1) == '"') { campo.append('"'); i++; }
                else if (c == '"') comillas = false;
                else campo.append(c);
            } else if (c == '"') {
                comillas = true;
            } else if (c == sep) {
                fila.add(campo.toString().trim());
                campo.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < texto.length() && texto.charAt(i + 1) == '\n') i++;
                fila.add(campo.toString().trim());
                campo.setLength(0);
                agregar(filas, fila);
                fila = new ArrayList<>();
            } else {
                campo.append(c);
            }
        }
        if (comillas) throw new ReglaNegocioException("El archivo tiene unas comillas sin cerrar");
        fila.add(campo.toString().trim());
        agregar(filas, fila);
        return filas;
    }

    /** El separador es el que aparece en la primera línea: punto y coma o, si no hay, coma. */
    private static char separador(String texto) {
        int fin = texto.indexOf('\n');
        String primera = fin < 0 ? texto : texto.substring(0, fin);
        return primera.indexOf(';') >= 0 ? ';' : ',';
    }

    private static void agregar(List<List<String>> filas, List<String> fila) {
        if (!(fila.size() == 1 && fila.get(0).isEmpty())) filas.add(fila);
    }
}
