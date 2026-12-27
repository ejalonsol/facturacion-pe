package pe.facturacion.reportes.dominio;

/** Puerto: convierte una {@link Hoja} en un archivo .xlsx. El adaptador vive en {@code infra}. */
public interface GeneradorHoja {

    byte[] xlsx(Hoja hoja);
}
