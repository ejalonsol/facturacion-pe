package pe.facturacion.ventas.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.dominio.EstadoComprobante;

import java.time.LocalDate;
import java.util.List;

/** Filtrado por la empresa activa (@TenantId). */
public interface ComprobanteVentaRepository extends JpaRepository<ComprobanteVenta, Long> {

    /** @param notas true: solo notas; false: solo facturas y boletas; null: todos */
    @Query("""
            select c from ComprobanteVenta c
            where (:q is null or lower(c.cliente.nombre) like :q or c.cliente.documento like :q
                   or lower(concat(c.serie, '-', c.numero)) like :q)
              and (:tipo is null or c.tipo = :tipo)
              and (:notas is null or (:notas = true and c.referenciaId is not null)
                   or (:notas = false and c.referenciaId is null))
              and (:estado is null or c.estado = :estado)
              and (:desde is null or c.fechaEmision >= :desde) and (:hasta is null or c.fechaEmision <= :hasta)
            order by c.fechaEmision desc, c.id desc
            """)
    Page<ComprobanteVenta> buscar(@Param("q") String q, @Param("tipo") TipoComprobante tipo,
                                  @Param("notas") Boolean notas, @Param("estado") EstadoComprobante estado,
                                  @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta, Pageable pageable);

    List<ComprobanteVenta> findByReferenciaIdOrderById(Long referenciaId);

    /** Para el Registro de Ventas: emitidos y anulados del rango, en orden de tipo, serie y número. */
    @Query("""
            select c from ComprobanteVenta c
            where c.fechaEmision between :desde and :hasta
            order by c.fechaEmision, c.tipo, c.serie, c.numero
            """)
    List<ComprobanteVenta> delPeriodo(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    /** Moneda, tipo, suma del total y cantidad de los comprobantes emitidos (no anulados) del rango. */
    @Query("""
            select c.moneda, c.tipo, sum(c.totales.total), count(c) from ComprobanteVenta c
            where c.estado = pe.facturacion.ventas.dominio.EstadoComprobante.EMITIDO
              and c.fechaEmision between :desde and :hasta
            group by c.moneda, c.tipo
            """)
    List<Object[]> totalesPorTipo(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    List<ComprobanteVenta> findByReferenciaIdAndTipoAndEstado(Long referenciaId, TipoComprobante tipo,
                                                              EstadoComprobante estado);

    boolean existsByReferenciaIdAndEstado(Long referenciaId, EstadoComprobante estado);
}
