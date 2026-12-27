package pe.facturacion.ventas.infra;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.GrayColor;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfGState;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import pe.facturacion.ventas.dominio.DocumentoImprimible;
import pe.facturacion.ventas.dominio.DocumentoImprimible.Dato;
import pe.facturacion.ventas.dominio.DocumentoImprimible.Fila;
import pe.facturacion.ventas.dominio.GeneradorPdf;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.util.List;

/** Adaptador de {@link GeneradorPdf} con OpenPDF: A4 vertical, en claro y con fuentes estándar del PDF. */
@Component
public class PdfOpenPdf implements GeneradorPdf {

    private static final Logger log = LoggerFactory.getLogger(PdfOpenPdf.class);

    private static final Color TINTA = new Color(0x1f, 0x29, 0x37);
    private static final Color TENUE = new Color(0x4b, 0x55, 0x63);
    private static final Color BORDE = new Color(0xd1, 0xd5, 0xdb);
    private static final Color CABECERA = new Color(0xf3, 0xf4, 0xf6);

    private static final Font TITULO = new Font(Font.HELVETICA, 12, Font.BOLD, TINTA);
    private static final Font EMPRESA = new Font(Font.HELVETICA, 11, Font.BOLD, TINTA);
    private static final Font NORMAL = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, TINTA);
    private static final Font NEGRITA = new Font(Font.HELVETICA, 8.5f, Font.BOLD, TINTA);
    private static final Font PEQUENA = new Font(Font.HELVETICA, 7.5f, Font.NORMAL, TENUE);

    @Override
    public byte[] generar(DocumentoImprimible d) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 36, 42);
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, salida);
            if (d.anulado()) writer.setPageEvent(new MarcaAnulado());
            doc.addTitle(d.titulo() + " " + d.numero());
            doc.addCreator("Facturación");
            doc.open();
            doc.add(cabecera(d));
            doc.add(datos(d.datos()));
            doc.add(lineas(d.filas()));
            doc.add(totales(d));
            if (!d.cuotas().isEmpty()) doc.add(cuotas(d.cuotas()));
            for (String l : d.leyendas()) {
                Paragraph p = new Paragraph(l, PEQUENA);
                p.setSpacingBefore(4);
                doc.add(p);
            }
            doc.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar el PDF", e);
        }
        return salida.toByteArray();
    }

    private PdfPTable cabecera(DocumentoImprimible d) {
        PdfPTable t = tabla(new float[]{62, 38});
        PdfPCell emisor = sinBorde();
        if (d.logo() != null) {
            try {
                Image logo = Image.getInstance(d.logo());
                logo.scaleToFit(150, 60);
                emisor.addElement(logo);
            } catch (Exception e) {
                log.warn("El logo no se pudo poner en el PDF: {}", e.getMessage()); // el comprobante sale igual
            }
        }
        var e = d.emisor();
        emisor.addElement(new Paragraph(e.razonSocial(), EMPRESA));
        if (e.nombreComercial() != null) emisor.addElement(new Paragraph(e.nombreComercial(), NORMAL));
        if (e.direccion() != null) emisor.addElement(new Paragraph(e.direccion(), NORMAL));
        String contacto = String.join(" · ", java.util.stream.Stream.of(e.telefono(), e.email())
                .filter(s -> s != null && !s.isBlank()).toList());
        if (!contacto.isEmpty()) emisor.addElement(new Paragraph(contacto, PEQUENA));
        t.addCell(emisor);

        PdfPCell caja = new PdfPCell();
        caja.setBorderColor(TINTA);
        caja.setBorderWidth(1.2f);
        caja.setPadding(10);
        caja.setVerticalAlignment(Element.ALIGN_MIDDLE);
        caja.addElement(centrado("RUC " + e.ruc(), TITULO));
        caja.addElement(centrado(d.titulo(), TITULO));
        caja.addElement(centrado(d.numero(), TITULO));
        t.addCell(caja);
        t.setSpacingAfter(12);
        return t;
    }

    private PdfPTable datos(List<Dato> datos) {
        PdfPTable t = tabla(new float[]{18, 32, 18, 32});
        for (Dato d : datos) {
            t.addCell(celda(d.etiqueta(), NEGRITA, null));
            t.addCell(celda(d.valor(), NORMAL, null));
        }
        if (datos.size() % 2 == 1) {
            t.addCell(celda("", NORMAL, null));
            t.addCell(celda("", NORMAL, null));
        }
        t.setSpacingAfter(10);
        return t;
    }

    private PdfPTable lineas(List<Fila> filas) {
        PdfPTable t = tabla(new float[]{9, 7, 13, 45, 12, 14});
        t.setHeaderRows(1);
        for (String h : new String[]{"Cant.", "Unid.", "Código", "Descripción", "P. unitario", "Importe"}) {
            PdfPCell c = celda(h, NEGRITA, CABECERA);
            c.setBorderWidthBottom(0.8f);
            c.setBorderColorBottom(BORDE);
            if (h.equals("P. unitario") || h.equals("Importe") || h.equals("Cant.")) c.setHorizontalAlignment(Element.ALIGN_RIGHT);
            t.addCell(c);
        }
        for (Fila f : filas) {
            t.addCell(derecha(celda(f.cantidad(), NORMAL, null)));
            t.addCell(celda(f.unidad(), NORMAL, null));
            t.addCell(celda(f.codigo() == null ? "" : f.codigo(), NORMAL, null));
            t.addCell(celda(f.descripcion(), NORMAL, null));
            t.addCell(derecha(celda(f.precioUnitario(), NORMAL, null)));
            t.addCell(derecha(celda(f.importe(), NORMAL, null)));
        }
        for (PdfPCell c : t.getRows().stream().skip(1).flatMap(r -> java.util.Arrays.stream(r.getCells())).toList()) {
            if (c != null) {
                c.setBorder(Rectangle.BOTTOM);
                c.setBorderColor(BORDE);
            }
        }
        t.setSpacingAfter(8);
        return t;
    }

    private PdfPTable totales(DocumentoImprimible d) {
        PdfPTable t = tabla(new float[]{60, 25, 15});
        int n = d.totales().size();
        PdfPCell letras = celda("SON: " + d.importeEnLetras(), NEGRITA, null);
        letras.setRowspan(Math.max(n, 1));
        letras.setVerticalAlignment(Element.ALIGN_TOP);
        t.addCell(letras);
        for (int i = 0; i < n; i++) {
            Dato dato = d.totales().get(i);
            boolean ultimo = i == n - 1;
            t.addCell(derecha(celda(dato.etiqueta(), ultimo ? NEGRITA : NORMAL, null)));
            t.addCell(derecha(celda(dato.valor(), ultimo ? NEGRITA : NORMAL, null)));
        }
        t.setSpacingAfter(10);
        return t;
    }

    private PdfPTable cuotas(List<Dato> cuotas) {
        PdfPTable t = tabla(new float[]{20, 20, 60});
        t.addCell(celda("Cuota", NEGRITA, CABECERA));
        t.addCell(derecha(celda("Monto", NEGRITA, CABECERA)));
        t.addCell(celda("Vencimiento", NEGRITA, CABECERA));
        int i = 0;
        for (Dato c : cuotas) {
            t.addCell(celda(String.valueOf(++i), NORMAL, null));
            t.addCell(derecha(celda(c.valor(), NORMAL, null)));
            t.addCell(celda(c.etiqueta(), NORMAL, null));
        }
        t.setSpacingAfter(8);
        return t;
    }

    private static PdfPTable tabla(float[] anchos) {
        PdfPTable t = new PdfPTable(anchos);
        t.setWidthPercentage(100);
        return t;
    }

    private static PdfPCell celda(String texto, Font fuente, Color fondo) {
        PdfPCell c = new PdfPCell(new Phrase(texto == null ? "" : texto, fuente));
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(3);
        c.setPaddingBottom(4);
        if (fondo != null) c.setBackgroundColor(fondo);
        return c;
    }

    private static PdfPCell derecha(PdfPCell c) {
        c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        return c;
    }

    private static PdfPCell sinBorde() {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        c.setPaddingRight(12);
        return c;
    }

    private static Paragraph centrado(String texto, Font fuente) {
        Paragraph p = new Paragraph(new Chunk(texto, fuente));
        p.setAlignment(Element.ALIGN_CENTER);
        return p;
    }

    /** Un comprobante anulado lleva la marca de agua en cada página. */
    private static final class MarcaAnulado extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            try {
                PdfContentByte cb = writer.getDirectContentUnder();
                PdfGState transparente = new PdfGState();
                transparente.setFillOpacity(0.18f);
                cb.saveState();
                cb.setGState(transparente);
                cb.beginText();
                cb.setFontAndSize(BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.WINANSI, false), 90);
                cb.setColorFill(new GrayColor(0.3f));
                Rectangle p = document.getPageSize();
                cb.showTextAligned(Element.ALIGN_CENTER, "ANULADO", p.getWidth() / 2, p.getHeight() / 2, 45);
                cb.endText();
                cb.restoreState();
            } catch (Exception e) {
                log.warn("No se pudo dibujar la marca de anulado: {}", e.getMessage());
            }
        }
    }
}
