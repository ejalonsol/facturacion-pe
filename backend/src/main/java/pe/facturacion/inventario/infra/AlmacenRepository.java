package pe.facturacion.inventario.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.inventario.dominio.Almacen;

/** Filtrado por la empresa activa (@TenantId). */
public interface AlmacenRepository extends JpaRepository<Almacen, Long> {

    boolean existsByCodigo(String codigo);

    boolean existsByCodigoAndIdNot(String codigo, Long id);

    @Query("""
            select a from Almacen a
            where (:q is null or lower(a.codigo) like :q or lower(a.nombre) like :q)
              and (:soloActivos = false or a.activo = true)
            """)
    Page<Almacen> buscar(@Param("q") String q, @Param("soloActivos") boolean soloActivos, Pageable pageable);
}
