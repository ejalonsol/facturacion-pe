package pe.facturacion.ventas.dominio;

import pe.facturacion.common.dominio.Moneda;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Importe en letras para el comprobante: «CIENTO DIECIOCHO CON 50/100 SOLES». */
public final class MontoEnLetras {

    private static final String[] UNIDADES = {"", "UNO", "DOS", "TRES", "CUATRO", "CINCO", "SEIS", "SIETE", "OCHO", "NUEVE",
            "DIEZ", "ONCE", "DOCE", "TRECE", "CATORCE", "QUINCE", "DIECISÉIS", "DIECISIETE", "DIECIOCHO", "DIECINUEVE",
            "VEINTE", "VEINTIUNO", "VEINTIDÓS", "VEINTITRÉS", "VEINTICUATRO", "VEINTICINCO", "VEINTISÉIS", "VEINTISIETE",
            "VEINTIOCHO", "VEINTINUEVE"};
    private static final String[] DECENAS = {"", "", "", "TREINTA", "CUARENTA", "CINCUENTA", "SESENTA", "SETENTA", "OCHENTA", "NOVENTA"};
    private static final String[] CENTENAS = {"", "CIENTO", "DOSCIENTOS", "TRESCIENTOS", "CUATROCIENTOS", "QUINIENTOS",
            "SEISCIENTOS", "SETECIENTOS", "OCHOCIENTOS", "NOVECIENTOS"};
    private static final long MAXIMO = 999_999_999_999L;

    private MontoEnLetras() {}

    public static String de(BigDecimal monto, Moneda moneda) {
        BigDecimal m = monto.setScale(2, RoundingMode.HALF_UP).abs();
        long entero = m.longValue();
        if (entero > MAXIMO) throw new IllegalArgumentException("Importe demasiado grande para escribirlo en letras");
        int centimos = m.remainder(BigDecimal.ONE).movePointRight(2).intValue();
        String nombre = moneda == Moneda.DOLARES ? "DÓLARES AMERICANOS" : "SOLES";
        return (entero == 0 ? "CERO" : numero(entero)) + " CON " + String.format("%02d", centimos) + "/100 " + nombre;
    }

    static String numero(long n) {
        if (n >= 1_000_000) {
            long millones = n / 1_000_000;
            long resto = n % 1_000_000;
            String m = millones == 1 ? "UN MILLÓN" : apocope(numero(millones)) + " MILLONES";
            return resto == 0 ? m : m + " " + numero(resto);
        }
        if (n >= 1000) {
            long miles = n / 1000;
            long resto = n % 1000;
            String m = miles == 1 ? "MIL" : apocope(numero(miles)) + " MIL";
            return resto == 0 ? m : m + " " + numero(resto);
        }
        return centenas((int) n);
    }

    private static String centenas(int n) {
        if (n == 100) return "CIEN";
        int c = n / 100;
        int resto = n % 100;
        String d = decenas(resto);
        if (c == 0) return d;
        return d.isEmpty() ? CENTENAS[c] : CENTENAS[c] + " " + d;
    }

    private static String decenas(int n) {
        if (n < 30) return UNIDADES[n];
        String d = DECENAS[n / 10];
        int u = n % 10;
        return u == 0 ? d : d + " Y " + UNIDADES[u];
    }

    /** «UNO» y «VEINTIUNO» pierden la última letra delante de MIL o MILLONES. */
    private static String apocope(String s) {
        if (s.endsWith("VEINTIUNO")) return s.substring(0, s.length() - 3) + "ÚN";
        if (s.endsWith("UNO")) return s.substring(0, s.length() - 1);
        return s;
    }
}
