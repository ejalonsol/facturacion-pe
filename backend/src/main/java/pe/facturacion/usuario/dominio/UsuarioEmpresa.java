package pe.facturacion.usuario.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import pe.facturacion.common.dominio.EntidadBase;
import pe.facturacion.common.seguridad.Rol;

/**
 * Acceso de un usuario a una empresa, con su rol en ella. La empresa se guarda por id:
 * este módulo no depende de las entidades del módulo de empresas.
 */
@Entity
@Table(name = "usuario_empresa")
public class UsuarioEmpresa extends EntidadBase {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Rol rol;

    protected UsuarioEmpresa() {}

    public UsuarioEmpresa(Usuario usuario, Long empresaId, Rol rol) {
        this.usuario = usuario;
        this.empresaId = empresaId;
        this.rol = rol;
    }

    public void cambiarRol(Rol nuevo) {
        rol = nuevo;
    }

    public Usuario getUsuario() { return usuario; }
    public Long getEmpresaId() { return empresaId; }
    public Rol getRol() { return rol; }
}
