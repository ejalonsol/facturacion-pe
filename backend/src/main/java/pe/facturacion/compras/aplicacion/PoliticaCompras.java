package pe.facturacion.compras.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.common.seguridad.UsuarioActual;

/** Las compras las ven, registran y anulan Almacén y Contabilidad (además de ADMIN y el superadministrador). */
@Component
public class PoliticaCompras {

    public void comprobar(UsuarioActual u) {
        if (!u.puede(Rol.ALMACEN, Rol.CONTADOR)) throw new PermisoDenegadoException("Solo Almacén o Contabilidad gestionan compras");
    }
}
