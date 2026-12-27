package pe.facturacion.catalogo.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadDeEmpresa;
import pe.facturacion.common.dominio.Textos;

/** Agrupación plana de productos. Con productos no se borra: se desactiva. */
@Entity
@Table(name = "categoria")
public class Categoria extends EntidadDeEmpresa {

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(length = 300)
    private String descripcion;

    @Column(nullable = false)
    private boolean activo = true;

    protected Categoria() {}

    public static Categoria crear(String nombre, String descripcion) {
        Categoria c = new Categoria();
        c.actualizar(nombre, descripcion);
        return c;
    }

    public void actualizar(String nombre, String descripcion) {
        this.nombre = Textos.obligatorio(nombre, "El nombre de la categoría es obligatorio");
        this.descripcion = Textos.limpio(descripcion);
    }

    public void activar() { activo = true; }
    public void desactivar() { activo = false; }

    public String getNombre() { return nombre; }
    public String getDescripcion() { return descripcion; }
    public boolean isActivo() { return activo; }
}
