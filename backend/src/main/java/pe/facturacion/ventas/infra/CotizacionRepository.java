package pe.facturacion.ventas.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.ventas.dominio.Cotizacion;
import pe.facturacion.ventas.dominio.EstadoCotizacion;

import java.time.LocalDate;

/** Filtrado por la empresa activa (@TenantId). */
public interface CotizacionRepository extends JpaRepository<Cotizacion, Long> {

    @Query("""
            select c from Cotizacion c
            where (:q is null or lower(c.cliente.nombre) like :q or c.cliente.documento like :q)
              and (:estado is null or c.estado = :estado)
              and (:desde is null or c.fecha >= :desde) and (:hasta is null or c.fecha <= :hasta)
            order by c.fecha desc, c.id desc
            """)
    Page<Cotizacion> buscar(@Param("q") String q, @Param("estado") EstadoCotizacion estado,
                            @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta, Pageable pageable);
}
