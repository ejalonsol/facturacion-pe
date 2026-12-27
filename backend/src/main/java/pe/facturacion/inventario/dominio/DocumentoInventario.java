package pe.facturacion.inventario.dominio;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.ReglaNegocioException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Ajuste (entrada o salida con un motivo de la tabla 12) o transferencia entre dos almacenes.
 * Genera sus movimientos al registrarse; no se edita, se anula.
 */
@Entity
@Table(name = "documento_inventario")
public class DocumentoInventario extends EntidadDeEmpresa {

    public static final int MAX_LINEAS = 200;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 14)
    private TipoDocumentoInventario tipo;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "almacen_id", nullable = false)
    private Long almacenId;

    @Column(name = "almacen_destino_id")
    private Long almacenDestinoId;

    @Column(nullable = false, columnDefinition = "char(2)")
    private OperacionInventario operacion;

    @Column(nullable = false, columnDefinition = "char(1)")
    private Sentido sentido;

    @Column(length = 300)
    private String observacion;

    @Column(nullable = false)
    private boolean anulado;

    @Column(name = "motivo_anulacion", length = 300)
    private String motivoAnulacion;

    @OneToMany(mappedBy = "documento", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numero")
    private List<LineaDocumentoInventario> lineas = new ArrayList<>();

    /** Producto y cantidad; el costo solo en entradas por ajuste (null: al costo promedio actual). */
    public record Linea(Long productoId, BigDecimal cantidad, BigDecimal costoUnitario) {}

    protected DocumentoInventario() {}

    public static DocumentoInventario ajuste(LocalDate fecha, Long almacenId, OperacionInventario operacion,
                                             Sentido sentido, String observacion, List<Linea> lineas) {
        if (operacion == null || !operacion.esDeAjuste()) throw new ReglaNegocioException("Elige el motivo del ajuste");
        if (sentido == null) throw new ReglaNegocioException("Indica si el ajuste es una entrada o una salida");
        if (!operacion.admite(sentido)) {
            throw new ReglaNegocioException("«" + operacion.descripcion() + "» no admite una "
                    + (sentido == Sentido.ENTRADA ? "entrada" : "salida"));
        }
        DocumentoInventario d = nuevo(TipoDocumentoInventario.AJUSTE, fecha, almacenId, observacion);
        d.operacion = operacion;
        d.sentido = sentido;
        d.agregar(lineas, sentido == Sentido.ENTRADA);
        return d;
    }

    public static DocumentoInventario transferencia(LocalDate fecha, Long origenId, Long destinoId,
                                                    String observacion, List<Linea> lineas) {
        if (destinoId == null) throw new ReglaNegocioException("Indica el almacén de destino");
        if (destinoId.equals(origenId)) throw new ReglaNegocioException("El almacén de destino debe ser otro");
        DocumentoInventario d = nuevo(TipoDocumentoInventario.TRANSFERENCIA, fecha, origenId, observacion);
        d.almacenDestinoId = destinoId;
        d.operacion = OperacionInventario.TRANSFERENCIA;
        d.sentido = Sentido.SALIDA;
        d.agregar(lineas, false);
        return d;
    }

    private static DocumentoInventario nuevo(TipoDocumentoInventario tipo, LocalDate fecha, Long almacenId,
                                             String observacion) {
        if (fecha == null) throw new ReglaNegocioException("Indica la fecha");
        if (almacenId == null) throw new ReglaNegocioException("Indica el almacén");
        DocumentoInventario d = new DocumentoInventario();
        d.tipo = tipo;
        d.fecha = fecha;
        d.almacenId = almacenId;
        d.observacion = Textos.limpio(observacion);
        if (d.observacion != null && d.observacion.length() > 300) {
            throw new ReglaNegocioException("La observación tiene como máximo 300 caracteres");
        }
        return d;
    }

    private void agregar(List<Linea> nuevas, boolean conCosto) {
        if (nuevas == null || nuevas.isEmpty()) throw new ReglaNegocioException("Agrega al menos un producto");
        if (nuevas.size() > MAX_LINEAS) throw new ReglaNegocioException("Como máximo " + MAX_LINEAS + " líneas");
        int n = 0;
        for (Linea l : nuevas) {
            n++;
            if (l.productoId() == null) throw new ReglaNegocioException("Línea " + n + ": elige el producto");
            if (l.cantidad() == null || l.cantidad().signum() <= 0) {
                throw new ReglaNegocioException("Línea " + n + ": la cantidad debe ser mayor que cero");
            }
            if (l.cantidad().stripTrailingZeros().scale() > 4) {
                throw new ReglaNegocioException("Línea " + n + ": la cantidad tiene como máximo 4 decimales");
            }
            if (l.costoUnitario() != null && l.costoUnitario().signum() < 0) {
                throw new ReglaNegocioException("Línea " + n + ": el costo no puede ser negativo");
            }
            lineas.add(new LineaDocumentoInventario(this, n, l.productoId(), l.cantidad(), conCosto ? l.costoUnitario() : null));
        }
    }

    public void anular(String motivo) {
        if (anulado) throw new ConflictoException("El documento ya está anulado");
        motivoAnulacion = Textos.obligatorio(motivo, "Indica el motivo de la anulación");
        if (motivoAnulacion.length() > 300) throw new ReglaNegocioException("El motivo tiene como máximo 300 caracteres");
        anulado = true;
    }

    /** AJ-000012 o TR-000007. */
    public String referencia() {
        return (tipo == TipoDocumentoInventario.AJUSTE ? "AJ-" : "TR-") + String.format("%06d", getId());
    }

    public OrigenMovimiento origen() {
        return tipo == TipoDocumentoInventario.AJUSTE ? OrigenMovimiento.AJUSTE : OrigenMovimiento.TRANSFERENCIA;
    }

    public TipoDocumentoInventario getTipo() { return tipo; }
    public LocalDate getFecha() { return fecha; }
    public Long getAlmacenId() { return almacenId; }
    public Long getAlmacenDestinoId() { return almacenDestinoId; }
    public OperacionInventario getOperacion() { return operacion; }
    public Sentido getSentido() { return sentido; }
    public String getObservacion() { return observacion; }
    public boolean isAnulado() { return anulado; }
    public String getMotivoAnulacion() { return motivoAnulacion; }
    public List<LineaDocumentoInventario> getLineas() { return List.copyOf(lineas); }
}
