package pe.facturacion;

import org.springframework.test.util.ReflectionTestUtils;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.common.seguridad.UsuarioActual;

/** Datos de prueba compartidos por las pruebas unitarias. */
public final class Fixtures {

    private Fixtures() {}

    public static final UsuarioActual SUPER = new UsuarioActual(1L, "super@test.pe", "Super", true, null, null);

    /** ADMIN trabajando en la empresa 10. */
    public static final UsuarioActual ADMIN_10 = new UsuarioActual(2L, "admin@test.pe", "Admin", false, 10L, Rol.ADMIN);

    /** VENDEDOR trabajando en la empresa 10. */
    public static final UsuarioActual VENDEDOR_10 =
            new UsuarioActual(3L, "vende@test.pe", "Vende", false, 10L, Rol.VENDEDOR);

    /** ALMACEN trabajando en la empresa 10. */
    public static final UsuarioActual ALMACEN_10 =
            new UsuarioActual(4L, "almacen@test.pe", "Almacen", false, 10L, Rol.ALMACEN);

    /** CONTADOR trabajando en la empresa 10. */
    public static final UsuarioActual CONTADOR_10 =
            new UsuarioActual(5L, "conta@test.pe", "Conta", false, 10L, Rol.CONTADOR);

    /** Asigna el id que normalmente pone la base de datos. */
    public static <T> T conId(T entidad, long id) {
        ReflectionTestUtils.setField(entidad, "id", id);
        return entidad;
    }
}
