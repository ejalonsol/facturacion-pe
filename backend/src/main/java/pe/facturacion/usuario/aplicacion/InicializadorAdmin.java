package pe.facturacion.usuario.aplicacion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.config.AppProperties;
import pe.facturacion.usuario.dominio.Usuario;
import pe.facturacion.usuario.infra.UsuarioRepository;

/** Crea el primer superadministrador cuando la base de datos no tiene usuarios. */
@Component
public class InicializadorAdmin implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InicializadorAdmin.class);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final AppProperties props;

    public InicializadorAdmin(UsuarioRepository usuarios, PasswordEncoder encoder, AppProperties props) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.props = props;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarios.count() > 0) return;
        AppProperties.Bootstrap b = props.bootstrap();
        if (b == null || b.adminPassword() == null || b.adminPassword().length() < Usuario.CLAVE_MINIMA) {
            log.warn("No hay usuarios y app.bootstrap.admin-password no está configurada (mínimo {} caracteres): "
                    + "no se puede crear el administrador inicial.", Usuario.CLAVE_MINIMA);
            return;
        }
        String nombre = b.adminNombre() == null || b.adminNombre().isBlank() ? "Administrador" : b.adminNombre();
        Usuario u = Usuario.crear(nombre, b.adminEmail(), encoder.encode(b.adminPassword()), true);
        usuarios.save(u);
        log.info("Creado el superadministrador inicial {}", u.getEmail());
    }
}
