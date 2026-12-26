package pe.facturacion.common.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;

/**
 * En producción el jar incluye el build del frontend en {@code static/}. Las rutas de la
 * aplicación (por ejemplo /usuarios) no son archivos: se responde con index.html y React
 * Router decide qué pantalla mostrar. La API y los archivos que no existen no se tocan.
 * En desarrollo no hay {@code static/index.html} y esta configuración no hace nada.
 */
@Configuration
public class SpaConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String ruta, Resource ubicacion) throws IOException {
                        Resource archivo = ubicacion.createRelative(ruta);
                        if (archivo.exists() && archivo.isReadable()) return archivo;
                        if (ruta.startsWith("api/") || ruta.contains(".")) return null;
                        Resource index = ubicacion.createRelative("index.html");
                        return index.exists() ? index : null;
                    }
                });
    }
}
