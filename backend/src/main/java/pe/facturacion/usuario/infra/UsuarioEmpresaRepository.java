package pe.facturacion.usuario.infra;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.usuario.dominio.UsuarioEmpresa;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UsuarioEmpresaRepository extends JpaRepository<UsuarioEmpresa, Long> {

    @Query("select ue from UsuarioEmpresa ue where ue.usuario.id = :usuarioId")
    List<UsuarioEmpresa> findByUsuarioId(@Param("usuarioId") Long usuarioId);

    /** Accesos de varios usuarios en una sola consulta (evita N+1 en los listados). */
    @Query("select ue from UsuarioEmpresa ue where ue.usuario.id in :usuarioIds")
    List<UsuarioEmpresa> findByUsuarioIdIn(@Param("usuarioIds") Collection<Long> usuarioIds);

    @Query("select ue from UsuarioEmpresa ue where ue.usuario.id = :usuarioId and ue.empresaId = :empresaId")
    Optional<UsuarioEmpresa> findByUsuarioIdAndEmpresaId(@Param("usuarioId") Long usuarioId,
                                                         @Param("empresaId") Long empresaId);
}
