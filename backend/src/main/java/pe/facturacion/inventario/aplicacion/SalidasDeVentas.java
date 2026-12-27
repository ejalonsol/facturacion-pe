package pe.facturacion.inventario.aplicacion;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import pe.facturacion.inventario.dominio.OperacionInventario;
import pe.facturacion.inventario.dominio.OrigenMovimiento;
import pe.facturacion.ventas.dominio.ComprobanteAnulado;
import pe.facturacion.ventas.dominio.ComprobanteEmitido;
import pe.facturacion.ventas.dominio.NotaCreditoEmitida;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Lleva las ventas al kardex. {@code @EventListener} es síncrono y corre en la transacción de la venta:
 * si la salida falla (stock insuficiente, mes cerrado, almacén inactivo), el comprobante no se emite.
 */
@Component
public class SalidasDeVentas {

    private final MotorInventario motor;

    public SalidasDeVentas(MotorInventario motor) {
        this.motor = motor;
    }

    @EventListener
    public void alEmitir(ComprobanteEmitido e) {
        if (e.salidas().isEmpty()) return; // solo servicios
        motor.salidas(e.almacenId(), e.fecha(), OperacionInventario.VENTA, OrigenMovimiento.VENTA, e.comprobanteId(),
                e.referencia(), e.salidas().stream()
                        .map(s -> new MotorInventario.Linea(s.productoId(), s.cantidad(), null)).toList());
    }

    /**
     * La devolución reingresa al costo con que salió en la venta (el de ese momento). Si un movimiento
     * con fecha anterior cambiara después ese costo, la devolución conserva el suyo.
     */
    @EventListener
    public void alDevolver(NotaCreditoEmitida e) {
        if (e.devoluciones().isEmpty()) return;
        Map<Long, BigDecimal> costos = motor.costosDeSalida(OrigenMovimiento.VENTA, e.comprobanteId());
        motor.entradas(e.almacenId(), e.fecha(), OperacionInventario.DEVOLUCION_RECIBIDA, OrigenMovimiento.NOTA_CREDITO,
                e.notaId(), e.referencia(), e.devoluciones().stream()
                        .map(d -> new MotorInventario.Linea(d.productoId(), d.cantidad(), costos.get(d.productoId())))
                        .toList());
    }

    /** Un comprobante o una nota anulados: se retiran sus movimientos, si los tenía. */
    @EventListener
    public void alAnular(ComprobanteAnulado e) {
        motor.anular(OrigenMovimiento.VENTA, e.comprobanteId());
        motor.anular(OrigenMovimiento.NOTA_CREDITO, e.comprobanteId());
    }
}
