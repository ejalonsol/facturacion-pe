package pe.facturacion.ventas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import pe.facturacion.common.dominio.TipoDocumento;
import pe.facturacion.common.dominio.Textos;

/**
 * Copia del cliente al emitir: el comprobante no cambia si luego se edita el cliente.
 * Sin cliente del maestro es «clientes varios», que solo admite una boleta pequeña.
 */
@Embeddable
public class ClienteComprobante {

    public static final String VARIOS = "CLIENTES VARIOS";

    @Column(name = "cliente_id")
    private Long clienteId;

    @Column(name = "cliente_tipo_documento", columnDefinition = "char(1)")
    private TipoDocumento tipoDocumento;

    @Column(name = "cliente_documento", length = 15)
    private String documento;

    @Column(name = "cliente_nombre", nullable = false, length = 200)
    private String nombre;

    @Column(name = "cliente_direccion", length = 300)
    private String direccion;

    @Column(name = "cliente_email", length = 150)
    private String email;

    protected ClienteComprobante() {}

    public static ClienteComprobante de(Long clienteId, TipoDocumento tipo, String documento, String nombre,
                                        String direccion, String email) {
        ClienteComprobante c = new ClienteComprobante();
        c.clienteId = clienteId;
        c.tipoDocumento = tipo;
        c.documento = documento;
        c.nombre = nombre;
        c.direccion = direccion;
        c.email = email;
        return c;
    }

    /** @param nombre opcional: por ejemplo, el nombre que dio el cliente en la caja */
    public static ClienteComprobante varios(String nombre) {
        String n = Textos.limpio(nombre);
        return de(null, null, null, n == null ? VARIOS : (n.length() > 200 ? n.substring(0, 200) : n), null, null);
    }

    public boolean tieneDocumento() { return tipoDocumento != null && documento != null; }
    public boolean tieneRuc() { return tipoDocumento == TipoDocumento.RUC && documento != null; }

    public Long getClienteId() { return clienteId; }
    public TipoDocumento getTipoDocumento() { return tipoDocumento; }
    public String getDocumento() { return documento; }
    public String getNombre() { return nombre; }
    public String getDireccion() { return direccion; }
    public String getEmail() { return email; }
}
