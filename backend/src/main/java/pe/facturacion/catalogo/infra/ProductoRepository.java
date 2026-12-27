package pe.facturacion.catalogo.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.catalogo.dominio.Producto;

import java.util.Collection;
import java.util.List;

/** Todas las consultas quedan filtradas por la empresa activa (@TenantId). */
public interface ProductoRepository extends JpaRepository<Producto, Long> {

    boolean existsByCodigo(String codigo);

    boolean existsByCodigoAndIdNot(String codigo, Long id);

    boolean existsByCategoriaId(Long categoriaId);

    List<Producto> findByCodigoIn(Collection<String> codigos);

    /** Para los resúmenes que usan otros módulos: con su categoría, sin una consulta por producto. */
    @Query("select p from Producto p left join fetch p.categoria where p.id in :ids")
    List<Producto> conCategoria(@Param("ids") Collection<Long> ids);

    /** Listado con su categoría en la misma consulta; nunca toca las imágenes. */
    @Query(value = """
            select p from Producto p left join fetch p.categoria c
            where (:q is null or lower(p.codigo) like :q or lower(p.descripcion) like :q)
              and (:categoriaId is null or c.id = :categoriaId)
              and (:soloActivos = false or p.activo = true)
            """,
            countQuery = """
            select count(p) from Producto p left join p.categoria c
            where (:q is null or lower(p.codigo) like :q or lower(p.descripcion) like :q)
              and (:categoriaId is null or c.id = :categoriaId)
              and (:soloActivos = false or p.activo = true)
            """)
    Page<Producto> buscar(@Param("q") String q, @Param("categoriaId") Long categoriaId,
                          @Param("soloActivos") boolean soloActivos, Pageable pageable);
}
