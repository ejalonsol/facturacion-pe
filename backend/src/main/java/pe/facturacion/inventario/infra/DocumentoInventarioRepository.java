package pe.facturacion.inventario.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.inventario.dominio.DocumentoInventario;
import pe.facturacion.inventario.dominio.TipoDocumentoInventario;

/** Filtrado por la empresa activa (@TenantId). */
public interface DocumentoInventarioRepository extends JpaRepository<DocumentoInventario, Long> {

    @Query("""
            select d from DocumentoInventario d
            where (:tipo is null or d.tipo = :tipo)
              and (:almacen is null or d.almacenId = :almacen or d.almacenDestinoId = :almacen)
            order by d.fecha desc, d.id desc
            """)
    Page<DocumentoInventario> buscar(@Param("tipo") TipoDocumentoInventario tipo, @Param("almacen") Long almacen,
                                     Pageable pageable);
}
