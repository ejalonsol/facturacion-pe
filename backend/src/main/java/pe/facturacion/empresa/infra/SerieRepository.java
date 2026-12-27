package pe.facturacion.empresa.infra;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.facturacion.empresa.dominio.Serie;
import pe.facturacion.empresa.dominio.TipoComprobante;

import java.util.List;

/** Filtrado por la empresa activa (@TenantId). */
public interface SerieRepository extends JpaRepository<Serie, Long> {

    boolean existsByTipoAndSerie(TipoComprobante tipo, String serie);

    List<Serie> findAllByOrderByTipoAscSerieAsc();
}
