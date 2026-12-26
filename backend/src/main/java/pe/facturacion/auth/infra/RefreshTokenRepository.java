package pe.facturacion.auth.infra;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.auth.dominio.RefreshToken;

import java.time.LocalDateTime;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @Query("select rt from RefreshToken rt join fetch rt.usuario where rt.tokenHash = :hash")
    Optional<RefreshToken> findByTokenHash(@Param("hash") String hash);

    @Modifying
    @Query("update RefreshToken rt set rt.revocado = true where rt.usuario.id = :usuarioId and rt.revocado = false")
    int revocarTodos(@Param("usuarioId") Long usuarioId);

    @Modifying
    @Query("delete from RefreshToken rt where rt.expiraEn < :limite")
    int borrarExpirados(@Param("limite") LocalDateTime limite);
}
