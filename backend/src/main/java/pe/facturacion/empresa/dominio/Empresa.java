package pe.facturacion.empresa.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadBase;
import pe.facturacion.common.dominio.Ruc;

/** Empresa emisora. Sus datos solo cambian a través de sus métodos de negocio. */
@Entity
@Table(name = "empresa")
public class Empresa extends EntidadBase {

    @Embedded
    private Ruc ruc;

    @Column(name = "razon_social", nullable = false, length = 200)
    private String razonSocial;

    @Column(name = "nombre_comercial", length = 200)
    private String nombreComercial;

    @Column(length = 300)
    private String direccion;

    @Column(length = 6, columnDefinition = "char(6)")
    private String ubigeo;

    @Column(length = 150)
    private String email;

    @Column(length = 30)
    private String telefono;

    @Column(nullable = false)
    private boolean activo = true;

    protected Empresa() {}

    public static Empresa registrar(Ruc ruc, DatosEmpresa datos) {
        Empresa e = new Empresa();
        e.ruc = ruc;
        e.actualizarDatos(datos);
        return e;
    }

    public void actualizarDatos(DatosEmpresa d) {
        razonSocial = d.razonSocial();
        nombreComercial = d.nombreComercial();
        direccion = d.direccion();
        ubigeo = d.ubigeo();
        email = d.email();
        telefono = d.telefono();
    }

    public void cambiarRuc(Ruc nuevo) {
        ruc = nuevo;
    }

    public void activar() {
        activo = true;
    }

    public void desactivar() {
        activo = false;
    }

    public Ruc getRuc() { return ruc; }
    public String getRazonSocial() { return razonSocial; }
    public String getNombreComercial() { return nombreComercial; }
    public String getDireccion() { return direccion; }
    public String getUbigeo() { return ubigeo; }
    public String getEmail() { return email; }
    public String getTelefono() { return telefono; }
    public boolean isActivo() { return activo; }
}
