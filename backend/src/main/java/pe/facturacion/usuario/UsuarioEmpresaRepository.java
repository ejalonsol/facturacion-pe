package pe.facturacion.usuario;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioEmpresaRepository extends JpaRepository<UsuarioEmpresa, Long> {

    @Query("select ue from UsuarioEmpresa ue join fetch ue.empresa where ue.usuario.id = :usuarioId order by ue.empresa.razonSocial")
    List<UsuarioEmpresa> findByUsuarioId(@Param("usuarioId") Long usuarioId);

    @Query("select ue from UsuarioEmpresa ue join fetch ue.empresa where ue.usuario.id = :usuarioId and ue.empresa.id = :empresaId")
    Optional<UsuarioEmpresa> findByUsuarioIdAndEmpresaId(@Param("usuarioId") Long usuarioId,
                                                         @Param("empresaId") Long empresaId);
}
