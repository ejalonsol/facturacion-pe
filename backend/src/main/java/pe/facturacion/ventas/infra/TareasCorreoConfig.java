package pe.facturacion.ventas.infra;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;

/**
 * Hilo aparte para enviar correos después del commit, sin hacer esperar la respuesta de la emisión.
 * Lleva consigo la sesión de quien emitió: así el envío ve la empresa activa (@TenantId) y sus datos.
 */
@Configuration
@EnableAsync
public class TareasCorreoConfig {

    public static final String EJECUTOR = "tareasCorreo";

    @Bean(EJECUTOR)
    public AsyncTaskExecutor tareasCorreo() {
        ThreadPoolTaskExecutor hilos = new ThreadPoolTaskExecutor();
        hilos.setCorePoolSize(1);
        hilos.setMaxPoolSize(2);
        hilos.setQueueCapacity(200);
        hilos.setThreadNamePrefix("correo-");
        hilos.initialize();
        return new DelegatingSecurityContextAsyncTaskExecutor(hilos);
    }
}
