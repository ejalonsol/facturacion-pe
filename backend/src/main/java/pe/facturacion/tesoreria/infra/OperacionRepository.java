package pe.facturacion.tesoreria.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.tesoreria.dominio.EstadoOperacion;
import pe.facturacion.tesoreria.dominio.OperacionTesoreria;
import pe.facturacion.tesoreria.dominio.TipoOperacion;

import java.time.LocalDate;
import java.util.List;

/** Filtrado por la empresa activa (@TenantId). */
public interface OperacionRepository extends JpaRepository<OperacionTesoreria, Long> {

    @Query("""
            select o from OperacionTesoreria o
            where o.tipo = :tipo
              and (:q is null or lower(o.terceroNombre) like :q or o.terceroDocumento like :q
                   or lower(o.numeroOperacion) like :q)
              and (:estado is null or o.estado = :estado)
              and (:desde is null or o.fecha >= :desde) and (:hasta is null or o.fecha <= :hasta)
            order by o.fecha desc, o.id desc
            """)
    Page<OperacionTesoreria> buscar(@Param("tipo") TipoOperacion tipo, @Param("q") String q,
                                    @Param("estado") EstadoOperacion estado, @Param("desde") LocalDate desde,
                                    @Param("hasta") LocalDate hasta, Pageable pageable);

    /** Los cobros o pagos vigentes aplicados a una cuenta. */
    @Query("""
            select distinct o from OperacionTesoreria o join o.aplicaciones a
            where a.cuentaId = :cuenta and o.estado = pe.facturacion.tesoreria.dominio.EstadoOperacion.VIGENTE
            order by o.fecha, o.id
            """)
    List<OperacionTesoreria> vigentesDeCuenta(@Param("cuenta") Long cuentaId);

    /** Lo cobrado o pagado en un rango, por moneda. */
    @Query("""
            select o.moneda, sum(o.total), count(o) from OperacionTesoreria o
            where o.tipo = :tipo and o.estado = pe.facturacion.tesoreria.dominio.EstadoOperacion.VIGENTE
              and o.fecha between :desde and :hasta
            group by o.moneda
            """)
    List<Object[]> totalesPorMoneda(@Param("tipo") TipoOperacion tipo, @Param("desde") LocalDate desde,
                                    @Param("hasta") LocalDate hasta);
}
