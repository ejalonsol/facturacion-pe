package pe.facturacion.common.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.annotations.TenantId;

/**
 * Base técnica de los datos que pertenecen a una empresa. Hibernate rellena {@code empresa_id}
 * con la empresa activa al insertar y la añade como filtro a cada consulta
 * ({@code @TenantId}), así que un servicio no puede ver ni tocar datos de otra empresa
 * aunque olvide filtrar.
 */
@MappedSuperclass
public abstract class EntidadDeEmpresa extends EntidadBase {

    @TenantId
    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    public Long getEmpresaId() { return empresaId; }
}
