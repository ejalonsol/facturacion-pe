package pe.facturacion.usuario.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.usuario.dominio.Usuario;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    @Query("""
            select u from Usuario u
            where (:q is null or lower(u.nombre) like :q or lower(u.email) like :q)
            """)
    Page<Usuario> buscar(@Param("q") String q, Pageable pageable);

    @Query("""
            select u from Usuario u
            where exists (select 1 from UsuarioEmpresa ue where ue.usuario = u and ue.empresaId = :empresaId)
              and (:q is null or lower(u.nombre) like :q or lower(u.email) like :q)
            """)
    Page<Usuario> buscarEnEmpresa(@Param("empresaId") Long empresaId, @Param("q") String q, Pageable pageable);
}
