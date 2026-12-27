package pe.facturacion.inventario.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ReglaNegocioException;

import java.util.Locale;

/** Lugar donde se guarda el stock. Las compras, ajustes y transferencias mueven su {@link Stock}. */
@Entity
@Table(name = "almacen")
public class Almacen extends EntidadDeEmpresa {

    @Column(nullable = false, length = 10)
    private String codigo;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(length = 300)
    private String direccion;

    @Column(nullable = false)
    private boolean activo = true;

    protected Almacen() {}

    public static Almacen crear(String codigo, String nombre, String direccion) {
        Almacen a = new Almacen();
        a.actualizar(codigo, nombre, direccion);
        return a;
    }

    public void actualizar(String codigo, String nombre, String direccion) {
        String c = Textos.obligatorio(codigo, "El código del almacén es obligatorio").toUpperCase(Locale.ROOT);
        if (!c.matches("[A-Z0-9-]{1,10}")) {
            throw new ReglaNegocioException("El código del almacén tiene hasta 10 letras, dígitos o guiones");
        }
        this.codigo = c;
        this.nombre = Textos.obligatorio(nombre, "El nombre del almacén es obligatorio");
        this.direccion = Textos.limpio(direccion);
    }

    public void activar() { activo = true; }
    public void desactivar() { activo = false; }

    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
    public String getDireccion() { return direccion; }
    public boolean isActivo() { return activo; }
}
