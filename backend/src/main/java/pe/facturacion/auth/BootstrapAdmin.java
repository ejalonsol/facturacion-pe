package pe.facturacion.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.AppProperties;
import pe.facturacion.usuario.Usuario;
import pe.facturacion.usuario.UsuarioRepository;

/** Crea el primer superadministrador cuando la base de datos no tiene usuarios. */
@Component
public class BootstrapAdmin implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdmin.class);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final AppProperties props;

    public BootstrapAdmin(UsuarioRepository usuarios, PasswordEncoder encoder, AppProperties props) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.props = props;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarios.count() > 0) return;
        AppProperties.Bootstrap b = props.bootstrap();
        if (b == null || b.adminPassword() == null || b.adminPassword().length() < 8) {
            log.warn("No hay usuarios y app.bootstrap.admin-password no está configurada (mínimo 8 caracteres): "
                    + "no se puede crear el administrador inicial.");
            return;
        }
        Usuario u = new Usuario();
        u.setNombre(b.adminNombre() == null || b.adminNombre().isBlank() ? "Administrador" : b.adminNombre());
        u.setEmail(b.adminEmail().trim().toLowerCase());
        u.setPasswordHash(encoder.encode(b.adminPassword()));
        u.setSuperadmin(true);
        u.setDebeCambiarClave(true);
        usuarios.save(u);
        log.info("Creado el superadministrador inicial {}", u.getEmail());
    }
}
