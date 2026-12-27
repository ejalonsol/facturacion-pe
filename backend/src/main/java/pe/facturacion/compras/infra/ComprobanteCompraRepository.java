package pe.facturacion.compras.infra;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.compras.dominio.ComprobanteCompra;
import pe.facturacion.compras.dominio.EstadoCompra;
import pe.facturacion.compras.dominio.TipoComprobanteCompra;

import java.time.LocalDate;

/** Filtrado por la empresa activa (@TenantId). */
public interface ComprobanteCompraRepository extends JpaRepository<ComprobanteCompra, Long> {

    boolean existsByProveedorIdAndTipoAndSerieAndNumero(Long proveedorId, TipoComprobanteCompra tipo, String serie,
                                                        int numero);

    /** Para el Registro de Compras: las registradas del rango, con sus líneas. */
    @Query("""
            select distinct c from ComprobanteCompra c left join fetch c.lineas
            where c.estado = pe.facturacion.compras.dominio.EstadoCompra.REGISTRADA
              and c.fechaEmision between :desde and :hasta
            order by c.fechaEmision, c.id
            """)
    List<ComprobanteCompra> delPeriodo(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    @Query("""
            select c from ComprobanteCompra c
            where (:q is null or lower(c.proveedorNombre) like :q or c.proveedorDocumento like :q
                   or lower(concat(c.serie, '-', c.numero)) like :q)
              and (:desde is null or c.fechaEmision >= :desde) and (:hasta is null or c.fechaEmision <= :hasta)
              and (:estado is null or c.estado = :estado)
            order by c.fechaEmision desc, c.id desc
            """)
    Page<ComprobanteCompra> buscar(@Param("q") String q, @Param("desde") LocalDate desde,
                                   @Param("hasta") LocalDate hasta, @Param("estado") EstadoCompra estado,
                                   Pageable pageable);
}
