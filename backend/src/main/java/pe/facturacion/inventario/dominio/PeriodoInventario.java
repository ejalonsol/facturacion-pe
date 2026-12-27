package pe.facturacion.inventario.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.error.ConflictoException;

import java.time.LocalDateTime;
import java.time.YearMonth;

/**
 * Mes de inventario. Cerrado, no admite movimientos con fecha en él, para que el kardex ya declarado no
 * cambie. Los meses se cierran en orden y solo se reabre el último cerrado (ver PeriodoService).
 */
@Entity
@Table(name = "periodo_inventario")
public class PeriodoInventario extends EntidadDeEmpresa {

    @Column(nullable = false)
    private int anio;

    @Column(nullable = false)
    private int mes;

    @Column(nullable = false)
    private boolean cerrado;

    @Column(name = "cerrado_por")
    private Long cerradoPor;

    @Column(name = "cerrado_en")
    private LocalDateTime cerradoEn;

    @Column(name = "reabierto_por")
    private Long reabiertoPor;

    @Column(name = "reabierto_en")
    private LocalDateTime reabiertoEn;

    protected PeriodoInventario() {}

    public static PeriodoInventario de(YearMonth mes) {
        PeriodoInventario p = new PeriodoInventario();
        p.anio = mes.getYear();
        p.mes = mes.getMonthValue();
        return p;
    }

    public void cerrar(Long usuarioId, LocalDateTime ahora) {
        if (cerrado) throw new ConflictoException("El mes " + mes() + " ya está cerrado");
        cerrado = true;
        cerradoPor = usuarioId;
        cerradoEn = ahora;
    }

    public void reabrir(Long usuarioId, LocalDateTime ahora) {
        if (!cerrado) throw new ConflictoException("El mes " + mes() + " no está cerrado");
        cerrado = false;
        reabiertoPor = usuarioId;
        reabiertoEn = ahora;
    }

    public YearMonth mes() { return YearMonth.of(anio, mes); }
    public boolean isCerrado() { return cerrado; }
    public Long getCerradoPor() { return cerradoPor; }
    public LocalDateTime getCerradoEn() { return cerradoEn; }
    public Long getReabiertoPor() { return reabiertoPor; }
    public LocalDateTime getReabiertoEn() { return reabiertoEn; }
}
