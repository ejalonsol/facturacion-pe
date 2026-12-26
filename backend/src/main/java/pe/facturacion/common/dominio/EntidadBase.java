package pe.facturacion.common.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import pe.facturacion.common.error.ConflictoException;

import java.time.LocalDateTime;

/**
 * Base técnica de las entidades: identificador, bloqueo optimista y auditoría
 * (quién y cuándo creó y modificó). Las fechas y el usuario los pone Spring Data
 * a partir del {@code Clock} y del {@code ContextoUsuario}.
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class EntidadBase {

    public static final String MENSAJE_VERSION =
            "Otra persona modificó este registro mientras lo editabas. Recarga y vuelve a intentarlo.";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(nullable = false)
    private long version;

    @CreatedDate
    @Column(name = "creado_en", nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    @LastModifiedDate
    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    @CreatedBy
    @Column(name = "creado_por", updatable = false)
    private Long creadoPor;

    @LastModifiedBy
    @Column(name = "actualizado_por")
    private Long actualizadoPor;

    /**
     * Rechaza la edición si el cliente la preparó sobre una versión que ya cambió.
     * {@code null} significa que el cliente no envió versión y no se comprueba.
     */
    public void comprobarVersion(Long esperada) {
        if (esperada != null && esperada != version) throw new ConflictoException(MENSAJE_VERSION);
    }

    public Long getId() { return id; }
    public long getVersion() { return version; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public LocalDateTime getActualizadoEn() { return actualizadoEn; }
    public Long getCreadoPor() { return creadoPor; }
    public Long getActualizadoPor() { return actualizadoPor; }
}
