package pe.facturacion.common.config;

import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.stereotype.Component;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.common.seguridad.UsuarioActual;

import java.util.Map;

/**
 * Indica a Hibernate la empresa activa de la petición, que usa como valor de {@code @TenantId}.
 * Sin empresa activa (inicio de sesión, arranque) devuelve {@link #SIN_EMPRESA}: las consultas
 * a datos de empresa no encuentran nada y los servicios exigen antes una empresa.
 */
@Component
public class ResolutorEmpresaActual implements CurrentTenantIdentifierResolver<Long>, HibernatePropertiesCustomizer {

    public static final Long SIN_EMPRESA = 0L;

    private final ContextoUsuario contexto;

    public ResolutorEmpresaActual(ContextoUsuario contexto) {
        this.contexto = contexto;
    }

    @Override
    public Long resolveCurrentTenantIdentifier() {
        return contexto.usuarioOpcional().map(UsuarioActual::empresaId).orElse(SIN_EMPRESA);
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }

    @Override
    public void customize(Map<String, Object> propiedades) {
        propiedades.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}
