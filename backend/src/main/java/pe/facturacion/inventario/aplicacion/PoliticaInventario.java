package pe.facturacion.inventario.aplicacion;

import org.springframework.stereotype.Component;
import pe.facturacion.common.error.PermisoDenegadoException;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.common.seguridad.UsuarioActual;

/**
 * Inventario: todos ven las cantidades en stock; los costos, el kardex y la valorización los ven Almacén y
 * Contabilidad; los ajustes y transferencias los hace Almacén; el mes lo cierra Contabilidad y solo un
 * administrador lo reabre. ADMIN y el superadministrador pueden todo.
 */
@Component
public class PoliticaInventario {

    public boolean veCostos(UsuarioActual u) {
        return u.puede(Rol.ALMACEN, Rol.CONTADOR);
    }

    public void comprobarConsultaValorizada(UsuarioActual u) {
        if (!veCostos(u)) throw new PermisoDenegadoException("Solo Almacén o Contabilidad ven costos y valorización");
    }

    public void comprobarDocumentos(UsuarioActual u) {
        if (!u.puede(Rol.ALMACEN)) throw new PermisoDenegadoException("Solo Almacén o un administrador hacen ajustes y transferencias");
    }

    public void comprobarCierre(UsuarioActual u) {
        if (!u.puede(Rol.CONTADOR)) throw new PermisoDenegadoException("Solo Contabilidad o un administrador cierran el mes");
    }

    public void comprobarReapertura(UsuarioActual u) {
        if (!u.esAdminEmpresa()) throw new PermisoDenegadoException("Solo un administrador reabre un mes cerrado");
    }
}
