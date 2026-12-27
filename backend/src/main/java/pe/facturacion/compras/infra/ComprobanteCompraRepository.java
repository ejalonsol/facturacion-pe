package pe.facturacion.compras.infra;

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
