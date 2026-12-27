package pe.facturacion.empresa.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.error.ReglaNegocioException;

import java.util.Locale;

/**
 * Serie de comprobantes con su último correlativo usado. Se puede empezar en un número
 * mayor que 0 para continuar la numeración de otro sistema. El correlativo lo asigna
 * la fase de ventas al emitir, con bloqueo de fila.
 */
@Entity
@Table(name = "serie")
public class Serie extends EntidadDeEmpresa {

    @Column(name = "tipo_comprobante", nullable = false, columnDefinition = "char(2)")
    private TipoComprobante tipo;

    @Column(nullable = false, columnDefinition = "char(4)")
    private String serie;

    @Column(nullable = false)
    private long correlativo;

    @Column(nullable = false)
    private boolean activo = true;

    protected Serie() {}

    public static Serie registrar(TipoComprobante tipo, String serie, long ultimoCorrelativo) {
        if (tipo == null) throw new ReglaNegocioException("Indica el tipo de comprobante");
        String s = serie == null ? null : serie.trim().toUpperCase(Locale.ROOT);
        if (!tipo.serieValida(s)) throw new ReglaNegocioException(tipo.errorSerie());
        if (ultimoCorrelativo < 0 || ultimoCorrelativo > 99_999_999L) {
            throw new ReglaNegocioException("El correlativo está entre 0 y 99999999");
        }
        Serie r = new Serie();
        r.tipo = tipo;
        r.serie = s;
        r.correlativo = ultimoCorrelativo;
        return r;
    }

    /** Al emitir: el siguiente número de la serie. Quien llama tiene la fila bloqueada. */
    public int siguienteCorrelativo() {
        if (!activo) throw new ReglaNegocioException("La serie " + serie + " está inactiva");
        if (correlativo >= 99_999_999L) throw new ReglaNegocioException("La serie " + serie + " llegó a su último número");
        correlativo++;
        return (int) correlativo;
    }

    public void activar() { activo = true; }
    public void desactivar() { activo = false; }

    public TipoComprobante getTipo() { return tipo; }
    public String getSerie() { return serie; }
    public long getCorrelativo() { return correlativo; }
    public boolean isActivo() { return activo; }
}
