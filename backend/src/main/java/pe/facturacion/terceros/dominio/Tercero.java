package pe.facturacion.terceros.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.MappedSuperclass;
import pe.facturacion.common.dominio.DocumentoIdentidad;
import pe.facturacion.common.dominio.EntidadDeEmpresa;

/**
 * Base técnica compartida por {@link Cliente} y {@link Proveedor}: tienen los mismos datos y reglas
 * pero son agregados distintos, en tablas distintas y sin consultas polimórficas.
 */
@MappedSuperclass
public abstract class Tercero extends EntidadDeEmpresa {

    @Embedded
    private DocumentoIdentidad documento;

    @Column(nullable = false, length = 200)
    private String nombre;

    @Column(length = 300)
    private String direccion;

    @Column(length = 150)
    private String email;

    @Column(length = 30)
    private String telefono;

    @Column(nullable = false)
    private boolean activo = true;

    protected Tercero() {}

    protected Tercero(DocumentoIdentidad documento, DatosTercero datos) {
        this.documento = documento;
        actualizar(datos);
    }

    public void actualizar(DatosTercero datos) {
        this.nombre = datos.nombre();
        this.direccion = datos.direccion();
        this.email = datos.email();
        this.telefono = datos.telefono();
    }

    public void cambiarDocumento(DocumentoIdentidad nuevo) {
        this.documento = nuevo;
    }

    public void activar() { activo = true; }
    public void desactivar() { activo = false; }

    public DocumentoIdentidad getDocumento() { return documento; }
    public String getNombre() { return nombre; }
    public String getDireccion() { return direccion; }
    public String getEmail() { return email; }
    public String getTelefono() { return telefono; }
    public boolean isActivo() { return activo; }
}
