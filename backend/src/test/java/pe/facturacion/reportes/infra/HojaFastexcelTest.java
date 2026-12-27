package pe.facturacion.reportes.infra;

import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;
import org.junit.jupiter.api.Test;
import pe.facturacion.reportes.dominio.Hoja;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HojaFastexcelTest {

    @Test
    void escribeTituloEncabezadoFilasYTotales() throws Exception {
        Hoja hoja = new Hoja("Registro", List.of("FORMATO 14.1", "PERIODO: 2026-12"),
                List.of(new Hoja.Columna("N.º", Hoja.Tipo.TEXTO, 6), new Hoja.Columna("Fecha", Hoja.Tipo.FECHA, 12),
                        new Hoja.Columna("Total", Hoja.Tipo.IMPORTE, 12), new Hoja.Columna("TC", Hoja.Tipo.TIPO_CAMBIO, 8)),
                List.of(Arrays.asList(1, LocalDate.of(2026, 12, 15), new BigDecimal("46.52"), new BigDecimal("1.000")),
                        Arrays.asList(2, null, new BigDecimal("-10.00"), null)),
                Arrays.asList("TOTALES", null, new BigDecimal("36.52"), null));
        byte[] xlsx = new HojaFastexcel().xlsx(hoja);
        try (ReadableWorkbook wb = new ReadableWorkbook(new ByteArrayInputStream(xlsx))) {
            // La fila vacía entre el título y el encabezado no se lee: se indexa por número de fila (desde 1).
            java.util.Map<Integer, Row> filas = new java.util.HashMap<>();
            for (Row r : wb.getFirstSheet().read()) filas.put(r.getRowNum() - 1, r);
            assertThat(wb.getFirstSheet().getName()).isEqualTo("Registro");
            assertThat(filas.get(0).getCellText(0)).isEqualTo("FORMATO 14.1");
            assertThat(filas.get(3).getCellText(2)).isEqualTo("Total");
            assertThat(filas.get(4).getCellText(0)).isEqualTo("1");
            assertThat(filas.get(4).getCellAsNumber(2)).contains(new BigDecimal("46.52"));
            assertThat(filas.get(4).getCellAsDate(1).map(d -> d.toLocalDate())).contains(LocalDate.of(2026, 12, 15));
            assertThat(filas.get(6).getCellText(0)).isEqualTo("TOTALES");
            assertThat(filas.get(6).getCellAsNumber(2)).contains(new BigDecimal("36.52"));
        }
    }
}
