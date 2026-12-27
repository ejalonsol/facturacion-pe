package pe.facturacion.inventario.infra;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.facturacion.inventario.dominio.PeriodoInventario;

import java.util.List;
import java.util.Optional;

/** Filtrado por la empresa activa (@TenantId). */
public interface PeriodoRepository extends JpaRepository<PeriodoInventario, Long> {

    Optional<PeriodoInventario> findByAnioAndMes(int anio, int mes);

    Optional<PeriodoInventario> findFirstByCerradoTrueOrderByAnioDescMesDesc();

    List<PeriodoInventario> findAllByOrderByAnioDescMesDesc();
}
