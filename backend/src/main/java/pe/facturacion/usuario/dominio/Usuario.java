package pe.facturacion.usuario.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadBase;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ReglaNegocioException;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Cuenta de usuario. Recibe la contraseña ya cifrada: el dominio no conoce el algoritmo.
 */
@Entity
@Table(name = "usuario")
public class Usuario extends EntidadBase {

    public static final int CLAVE_MINIMA = 8;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(nullable = false, length = 150, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    /** Puede crear empresas y administrar todos los usuarios. */
    @Column(nullable = false)
    private boolean superadmin;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "debe_cambiar_clave", nullable = false)
    private boolean debeCambiarClave;

    @Column(name = "ultimo_acceso")
    private LocalDateTime ultimoAcceso;

    protected Usuario() {}

    /** Alta hecha por otra persona: el usuario deberá cambiar la contraseña al entrar. */
    public static Usuario crear(String nombre, String email, String claveCifrada, boolean superadmin) {
        Usuario u = new Usuario();
        u.actualizarDatos(nombre, email);
        u.passwordHash = claveCifrada;
        u.superadmin = superadmin;
        u.debeCambiarClave = true;
        return u;
    }

    public static String normalizarEmail(String email) {
        return Textos.obligatorio(email, "El email es obligatorio").toLowerCase(Locale.ROOT);
    }

    /** Comprueba la longitud de una contraseña en claro antes de cifrarla. */
    public static void validarClave(String clave) {
        if (clave == null || clave.length() < CLAVE_MINIMA) {
            throw new ReglaNegocioException("La contraseña debe tener al menos " + CLAVE_MINIMA + " caracteres");
        }
    }

    public void actualizarDatos(String nombre, String email) {
        this.nombre = Textos.obligatorio(nombre, "El nombre es obligatorio");
        this.email = normalizarEmail(email);
    }

    public void activar() {
        activo = true;
    }

    public void desactivar() {
        activo = false;
    }

    public void definirSuperadmin(boolean valor) {
        superadmin = valor;
    }

    /** Otra persona pone la contraseña: el usuario deberá cambiarla. */
    public void restablecerClave(String claveCifrada) {
        passwordHash = claveCifrada;
        debeCambiarClave = true;
    }

    /** El propio usuario elige su contraseña. */
    public void cambiarClave(String claveCifrada) {
        passwordHash = claveCifrada;
        debeCambiarClave = false;
    }

    public void registrarAcceso(LocalDateTime cuando) {
        ultimoAcceso = cuando;
    }

    public String getNombre() { return nombre; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isSuperadmin() { return superadmin; }
    public boolean isActivo() { return activo; }
    public boolean isDebeCambiarClave() { return debeCambiarClave; }
    public LocalDateTime getUltimoAcceso() { return ultimoAcceso; }
}
