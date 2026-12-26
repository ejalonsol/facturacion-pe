package pe.facturacion.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cookie cookie, Bootstrap bootstrap) {

    public record Jwt(String secret, int accessMinutes, int refreshDays) {}

    public record Cookie(boolean secure) {}

    public record Bootstrap(String adminNombre, String adminEmail, String adminPassword) {}
}
