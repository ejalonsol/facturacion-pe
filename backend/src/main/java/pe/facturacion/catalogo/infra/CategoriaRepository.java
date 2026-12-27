package pe.facturacion.catalogo.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.catalogo.dominio.Categoria;

/** Todas las consultas quedan filtradas por la empresa activa (@TenantId). */
public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    boolean existsByNombre(String nombre);

    boolean existsByNombreAndIdNot(String nombre, Long id);

    @Query("""
            select c from Categoria c
            where (:q is null or lower(c.nombre) like :q or lower(c.descripcion) like :q)
              and (:soloActivas = false or c.activo = true)
            """)
    Page<Categoria> buscar(@Param("q") String q, @Param("soloActivas") boolean soloActivas, Pageable pageable);
}
