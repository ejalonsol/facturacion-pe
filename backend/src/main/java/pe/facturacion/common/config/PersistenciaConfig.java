package pe.facturacion.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.common.seguridad.UsuarioActual;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

/** Reloj de la aplicación (inyectable para poder probar) y auditoría de las entidades. */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditor", dateTimeProviderRef = "fechaHora")
public class PersistenciaConfig {

    public static final ZoneId ZONA = ZoneId.of("America/Lima");

    @Bean
    public Clock clock() {
        return Clock.system(ZONA);
    }

    /** Usuario que crea o modifica; vacío en procesos sin sesión (arranque, inicio de sesión). */
    @Bean
    public AuditorAware<Long> auditor(ContextoUsuario contexto) {
        return () -> contexto.usuarioOpcional().map(UsuarioActual::id);
    }

    @Bean
    public DateTimeProvider fechaHora(Clock clock) {
        return () -> Optional.of(LocalDateTime.now(clock));
    }
}
