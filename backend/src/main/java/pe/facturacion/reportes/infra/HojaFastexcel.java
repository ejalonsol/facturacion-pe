package pe.facturacion.reportes.infra;

import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.springframework.stereotype.Component;
import pe.facturacion.reportes.dominio.GeneradorHoja;
import pe.facturacion.reportes.dominio.Hoja;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Adaptador de {@link GeneradorHoja} con fastexcel: escribe el .xlsx en memoria, sin Apache POI. */
@Component
public class HojaFastexcel implements GeneradorHoja {

    private static final String FORMATO_FECHA = "dd/mm/yyyy";
    private static final String FORMATO_IMPORTE = "#,##0.00";
    private static final String FORMATO_TIPO_CAMBIO = "0.000";
    private static final String FONDO_ENCABEZADO = "D9E1F2";

    @Override
    public byte[] xlsx(Hoja hoja) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try {
            Workbook wb = new Workbook(salida, "Facturacion", "1.0");
            Worksheet ws = wb.newWorksheet(hoja.nombre());
            int fila = 0;
            for (String linea : hoja.titulo()) {
                ws.value(fila, 0, linea);
                if (fila == 0) ws.style(fila, 0).bold().set();
                fila++;
            }
            fila++;
            List<Hoja.Columna> cols = hoja.columnas();
            for (int c = 0; c < cols.size(); c++) {
                ws.width(c, cols.get(c).ancho());
                ws.value(fila, c, cols.get(c).nombre());
                ws.style(fila, c).bold().fillColor(FONDO_ENCABEZADO).wrapText(true).set();
            }
            ws.freezePane(0, fila + 1);
            fila++;
            for (List<Object> f : hoja.filas()) escribir(ws, fila++, cols, f, false);
            if (hoja.totales() != null) escribir(ws, fila, cols, hoja.totales(), true);
            wb.finish();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo generar el Excel", e);
        }
        return salida.toByteArray();
    }

    private static void escribir(Worksheet ws, int fila, List<Hoja.Columna> cols, List<Object> valores, boolean negrita) {
        for (int c = 0; c < cols.size(); c++) {
            Object v = valores.get(c);
            if (v == null) continue;
            switch (v) {
                case LocalDate d -> ws.value(fila, c, d);
                case BigDecimal n -> ws.value(fila, c, n);
                case Number n -> ws.value(fila, c, n.toString()); // correlativos y números: texto, como en el PLE
                default -> ws.value(fila, c, v.toString());
            }
            String formato = switch (cols.get(c).tipo()) {
                case FECHA -> FORMATO_FECHA;
                case IMPORTE -> FORMATO_IMPORTE;
                case TIPO_CAMBIO -> FORMATO_TIPO_CAMBIO;
                case TEXTO -> null;
            };
            if (formato != null && negrita) ws.style(fila, c).format(formato).bold().set();
            else if (formato != null) ws.style(fila, c).format(formato).set();
            else if (negrita) ws.style(fila, c).bold().set();
        }
    }
}
