package pe.facturacion.terceros.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.common.dominio.TipoDocumento;
import pe.facturacion.terceros.dominio.Proveedor;

/** Filtrado por la empresa activa (@TenantId). */
public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    boolean existsByDocumentoTipoAndDocumentoNumero(TipoDocumento tipo, String numero);

    boolean existsByDocumentoTipoAndDocumentoNumeroAndIdNot(TipoDocumento tipo, String numero, Long id);

    @Query("""
            select t from Proveedor t
            where (:q is null or lower(t.nombre) like :q or t.documento.numero like :q)
              and (:soloActivos = false or t.activo = true)
            """)
    Page<Proveedor> buscar(@Param("q") String q, @Param("soloActivos") boolean soloActivos, Pageable pageable);
}
