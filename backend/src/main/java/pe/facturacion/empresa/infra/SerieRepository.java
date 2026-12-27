package pe.facturacion.empresa.infra;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.empresa.dominio.Serie;
import pe.facturacion.empresa.dominio.TipoComprobante;

import java.util.List;
import java.util.Optional;

/** Filtrado por la empresa activa (@TenantId). */
public interface SerieRepository extends JpaRepository<Serie, Long> {

    boolean existsByTipoAndSerie(TipoComprobante tipo, String serie);

    List<Serie> findAllByOrderByTipoAscSerieAsc();

    List<Serie> findByActivoTrueOrderByTipoAscSerieAsc();

    /** Bloquea la fila hasta el commit: dos emisiones a la vez no repiten número. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Serie s where s.tipo = :tipo and s.serie = :serie")
    Optional<Serie> paraEmitir(@Param("tipo") TipoComprobante tipo, @Param("serie") String serie);
}
