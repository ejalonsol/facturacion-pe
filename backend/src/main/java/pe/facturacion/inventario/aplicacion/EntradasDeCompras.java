package pe.facturacion.inventario.aplicacion;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import pe.facturacion.compras.dominio.CompraAnulada;
import pe.facturacion.compras.dominio.CompraRegistrada;
import pe.facturacion.inventario.dominio.OperacionInventario;
import pe.facturacion.inventario.dominio.OrigenMovimiento;

/**
 * Lleva las compras al kardex. {@code @EventListener} es síncrono y corre en la transacción de la compra:
 * si el ingreso falla (mes cerrado, almacén inactivo, stock que quedaría negativo al anular), la compra
 * tampoco se registra ni se anula.
 */
@Component
public class EntradasDeCompras {

    private final MotorInventario motor;

    public EntradasDeCompras(MotorInventario motor) {
        this.motor = motor;
    }

    @EventListener
    public void alRegistrar(CompraRegistrada e) {
        if (e.entradas().isEmpty()) return; // solo servicios o productos sin control de stock
        motor.entradas(e.almacenId(), e.fecha(), OperacionInventario.COMPRA, OrigenMovimiento.COMPRA, e.compraId(),
                e.referencia(), e.entradas().stream()
                        .map(l -> new MotorInventario.Linea(l.productoId(), l.cantidad(), l.costoUnitario()))
                        .toList());
    }

    @EventListener
    public void alAnular(CompraAnulada e) {
        motor.anular(OrigenMovimiento.COMPRA, e.compraId());
    }
}
