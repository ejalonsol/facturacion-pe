package pe.facturacion.common.infra;

import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.springframework.data.jpa.repository.support.JpaEntityInformation;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;
import pe.facturacion.common.dominio.EntidadDeEmpresa;

import java.util.Objects;
import java.util.Optional;

/**
 * Base de todos los repositorios. Hibernate aplica {@code @TenantId} a las consultas, pero no a la
 * carga directa por id ({@code find}); aquí se descarta el registro si es de otra empresa, de modo
 * que ningún servicio pueda olvidarlo. La prueba de integración de maestros lo comprueba.
 */
public class RepositorioBase<T, ID> extends SimpleJpaRepository<T, ID> {

    private final EntityManager em;

    public RepositorioBase(JpaEntityInformation<T, ?> informacion, EntityManager em) {
        super(informacion, em);
        this.em = em;
    }

    @Override
    public Optional<T> findById(ID id) {
        return super.findById(id).filter(this::deLaEmpresaActiva);
    }

    @Override
    public boolean existsById(ID id) {
        return findById(id).isPresent();
    }

    private boolean deLaEmpresaActiva(T entidad) {
        if (!(entidad instanceof EntidadDeEmpresa e)) return true;
        return Objects.equals(e.getEmpresaId(), em.unwrap(Session.class).getTenantIdentifierValue());
    }
}
