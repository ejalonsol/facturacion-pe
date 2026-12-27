package pe.facturacion.inventario.infra;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.inventario.dominio.Stock;

import java.util.Optional;

/** Filtrado por la empresa activa (@TenantId). */
public interface StockRepository extends JpaRepository<Stock, Long> {

    /** SELECT ... FOR UPDATE: dos usuarios no mueven a la vez el mismo producto en el mismo almacén. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Stock s where s.productoId = :producto and s.almacenId = :almacen")
    Optional<Stock> paraActualizar(@Param("producto") Long producto, @Param("almacen") Long almacen);

    /** Con el producto del catálogo para buscar por código o descripción y comparar con el stock mínimo. */
    @Query("""
            select s from Stock s join Producto p on p.id = s.productoId
            where (:almacen is null or s.almacenId = :almacen)
              and (:q is null or lower(p.codigo) like :q or lower(p.descripcion) like :q)
              and (:bajoMinimo = false or (p.stockMinimo is not null and s.cantidad < p.stockMinimo))
              and (:conSaldo = false or s.cantidad > 0)
            order by p.descripcion, s.almacenId
            """)
    Page<Stock> buscar(@Param("almacen") Long almacen, @Param("q") String q, @Param("bajoMinimo") boolean bajoMinimo,
                       @Param("conSaldo") boolean conSaldo, Pageable pageable);
}
