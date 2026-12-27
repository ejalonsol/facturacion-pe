package pe.facturacion.inventario.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.inventario.dominio.Movimiento;
import pe.facturacion.inventario.dominio.OrigenMovimiento;

import java.time.LocalDate;
import java.util.List;

/** Filtrado por la empresa activa (@TenantId). Los anulados no cuentan para los saldos. */
public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

    /** El último movimiento vigente antes de la fecha: su saldo es el saldo inicial de ese día. */
    @Query("""
            select m from Movimiento m
            where m.productoId = :producto and m.almacenId = :almacen and m.anulado = false and m.fecha < :fecha
            order by m.fecha desc, m.id desc
            """)
    List<Movimiento> anteriores(@Param("producto") Long producto, @Param("almacen") Long almacen,
                                @Param("fecha") LocalDate fecha, Pageable limite);

    @Query("""
            select m from Movimiento m
            where m.productoId = :producto and m.almacenId = :almacen and m.anulado = false and m.fecha >= :fecha
            order by m.fecha, m.id
            """)
    List<Movimiento> desde(@Param("producto") Long producto, @Param("almacen") Long almacen,
                           @Param("fecha") LocalDate fecha);

    @Query("""
            select m from Movimiento m
            where m.productoId = :producto and m.almacenId = :almacen and m.anulado = false
              and m.fecha between :desde and :hasta
            order by m.fecha, m.id
            """)
    List<Movimiento> entre(@Param("producto") Long producto, @Param("almacen") Long almacen,
                           @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    List<Movimiento> findByOrigenAndOrigenIdAndAnuladoFalse(OrigenMovimiento origen, Long origenId);

    /** Para la valorización: el último movimiento vigente de cada producto y almacén hasta la fecha. */
    @Query("""
            select m from Movimiento m
            where m.anulado = false and m.fecha <= :fecha and (:almacen is null or m.almacenId = :almacen)
              and not exists (
                select 1 from Movimiento o
                where o.productoId = m.productoId and o.almacenId = m.almacenId and o.anulado = false
                  and o.fecha <= :fecha and (o.fecha > m.fecha or (o.fecha = m.fecha and o.id > m.id)))
            order by m.almacenId, m.productoId
            """)
    List<Movimiento> ultimosHasta(@Param("fecha") LocalDate fecha, @Param("almacen") Long almacen);

    @Query("""
            select m from Movimiento m
            where (:almacen is null or m.almacenId = :almacen) and (:producto is null or m.productoId = :producto)
              and (:desde is null or m.fecha >= :desde) and (:hasta is null or m.fecha <= :hasta)
            order by m.fecha desc, m.id desc
            """)
    Page<Movimiento> buscar(@Param("almacen") Long almacen, @Param("producto") Long producto,
                            @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta, Pageable pageable);
}
