package pe.facturacion.ventas.dominio;

/** Puerto: dibuja un documento en PDF (A4, siempre en tema claro porque se imprime). */
public interface GeneradorPdf {

    byte[] generar(DocumentoImprimible documento);
}
