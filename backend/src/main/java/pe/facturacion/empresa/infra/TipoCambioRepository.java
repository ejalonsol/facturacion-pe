package pe.facturacion.empresa.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.facturacion.empresa.dominio.TipoCambio;

import java.time.LocalDate;
import java.util.Optional;

/** Filtrado por la empresa activa (@TenantId). */
public interface TipoCambioRepository extends JpaRepository<TipoCambio, Long> {

    boolean existsByFecha(LocalDate fecha);

    Optional<TipoCambio> findByFecha(LocalDate fecha);

    Page<TipoCambio> findAllByOrderByFechaDesc(Pageable pageable);
}
