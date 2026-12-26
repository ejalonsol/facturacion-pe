package pe.facturacion.empresa.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.empresa.dominio.Empresa;

import java.util.List;

public interface EmpresaRepository extends JpaRepository<Empresa, Long> {

    boolean existsByRucNumero(String ruc);

    boolean existsByRucNumeroAndIdNot(String ruc, Long id);

    List<Empresa> findByActivoTrueOrderByRazonSocial();

    @Query("""
            select e from Empresa e
            where (:q is null or lower(e.razonSocial) like :q
                   or lower(e.nombreComercial) like :q or e.ruc.numero like :q)
            """)
    Page<Empresa> buscar(@Param("q") String q, Pageable pageable);
}
