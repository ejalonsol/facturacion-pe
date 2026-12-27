package pe.facturacion.empresa.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadBase;
import pe.facturacion.common.dominio.Ruc;

import java.math.BigDecimal;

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

    @Column(name = "cuenta_detracciones", length = 20)
    private String cuentaDetracciones;

    /** Porcentaje sobre el precio de compra con IGV con que se propone el precio de venta. */
    @Column(name = "margen_venta", nullable = false, precision = 6, scale = 2)
    private BigDecimal margenVenta = DatosEmpresa.MARGEN_POR_DEFECTO;

    /** Días hacia atrás que admite la fecha de emisión de una venta. */
    @Column(name = "dias_emision_atrasada", nullable = false)
    private int diasEmisionAtrasada = DatosEmpresa.DIAS_EMISION_POR_DEFECTO;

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
        cuentaDetracciones = d.cuentaDetracciones();
        margenVenta = d.margenVenta();
        diasEmisionAtrasada = d.diasEmisionAtrasada();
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
    public String getCuentaDetracciones() { return cuentaDetracciones; }
    public BigDecimal getMargenVenta() { return margenVenta; }
    public int getDiasEmisionAtrasada() { return diasEmisionAtrasada; }
    public boolean isActivo() { return activo; }
}
