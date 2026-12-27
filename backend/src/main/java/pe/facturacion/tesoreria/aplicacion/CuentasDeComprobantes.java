package pe.facturacion.tesoreria.aplicacion;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import pe.facturacion.compras.dominio.CompraAnulada;
import pe.facturacion.compras.dominio.CompraPorPagar;
import pe.facturacion.tesoreria.dominio.Cuenta;
import pe.facturacion.tesoreria.dominio.TerceroCuenta;
import pe.facturacion.tesoreria.dominio.TipoAbono;
import pe.facturacion.tesoreria.dominio.TipoCuenta;
import pe.facturacion.tesoreria.infra.CuentaRepository;
import pe.facturacion.ventas.dominio.ComprobanteAnulado;
import pe.facturacion.ventas.dominio.CreditoAplicado;
import pe.facturacion.ventas.dominio.VentaPorCobrar;

import java.util.List;

/**
 * Lleva los comprobantes a las cuentas por cobrar y por pagar. {@code @EventListener} es síncrono y corre en
 * la transacción del comprobante: si la cuenta no se puede abrir o anular, el comprobante tampoco se emite ni
 * se anula.
 */
@Component
public class CuentasDeComprobantes {

    private final CuentaRepository cuentas;
    private final OperacionService operaciones;

    public CuentasDeComprobantes(CuentaRepository cuentas, OperacionService operaciones) {
        this.cuentas = cuentas;
        this.operaciones = operaciones;
    }

    @EventListener
    public void alEmitir(VentaPorCobrar e) {
        Cuenta c = cuentas.save(Cuenta.abrir(TipoCuenta.COBRAR, e.comprobanteId(), e.tipoComprobante(), e.referencia(),
                new TerceroCuenta(e.clienteId(), e.clienteTipoDocumento(), e.clienteDocumento(), e.clienteNombre()),
                e.moneda(), e.fechaEmision(), e.importe(),
                e.vencimientos().stream().map(v -> new Cuenta.Parte(v.fecha(), v.monto())).toList()));
        if (e.cobro() != null) operaciones.registrarInmediata(c, e.cobro());
    }

    @EventListener
    public void alRegistrar(CompraPorPagar e) {
        Cuenta c = cuentas.save(Cuenta.abrir(TipoCuenta.PAGAR, e.compraId(), e.tipoComprobante(), e.referencia(),
                new TerceroCuenta(e.proveedorId(), e.proveedorTipoDocumento(), e.proveedorDocumento(), e.proveedorNombre()),
                e.moneda(), e.fechaEmision(), e.total(), List.of(new Cuenta.Parte(e.fechaVencimiento(), e.total()))));
        if (e.pago() != null) operaciones.registrarInmediata(c, e.pago());
    }

    /** La nota de crédito reduce lo que se debe por el comprobante que modifica. */
    @EventListener
    public void alAcreditar(CreditoAplicado e) {
        cuentas.deOrigenParaActualizar(TipoCuenta.COBRAR, e.comprobanteId())
                .orElseThrow(() -> new IllegalStateException("El comprobante " + e.comprobanteId() + " no tiene cuenta por cobrar"))
                .acreditar(e.notaId(), e.fecha(), e.monto());
    }

    /** Un comprobante anulado anula su cuenta; una nota de crédito anulada devuelve su monto a la cuenta. */
    @EventListener
    public void alAnular(ComprobanteAnulado e) {
        cuentas.deOrigenParaActualizar(TipoCuenta.COBRAR, e.comprobanteId()).ifPresent(this::anular);
        for (Cuenta c : cuentas.conAbono(TipoAbono.NOTA_CREDITO, e.comprobanteId())) {
            c.retirar(TipoAbono.NOTA_CREDITO, e.comprobanteId());
        }
    }

    @EventListener
    public void alAnular(CompraAnulada e) {
        cuentas.deOrigenParaActualizar(TipoCuenta.PAGAR, e.compraId()).ifPresent(this::anular);
    }

    private void anular(Cuenta c) {
        operaciones.anularInmediatas(c);
        c.anular();
    }
}
