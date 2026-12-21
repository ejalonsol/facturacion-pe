package pe.facturacion.usuario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import pe.facturacion.common.BaseEntity;
import pe.facturacion.empresa.Empresa;

/** Acceso de un usuario a una empresa, con su rol en ella. */
@Entity
@Table(name = "usuario_empresa")
public class UsuarioEmpresa extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empresa_id")
    private Empresa empresa;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Rol rol;

    protected UsuarioEmpresa() {}

    public UsuarioEmpresa(Usuario usuario, Empresa empresa, Rol rol) {
        this.usuario = usuario;
        this.empresa = empresa;
        this.rol = rol;
    }

    public Usuario getUsuario() { return usuario; }
    public Empresa getEmpresa() { return empresa; }
    public Rol getRol() { return rol; }
    public void setRol(Rol rol) { this.rol = rol; }
}
