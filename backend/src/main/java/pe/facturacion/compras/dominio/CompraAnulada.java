package pe.facturacion.compras.dominio;

/** Evento de dominio: se anuló una compra. Inventario retira sus entradas en la misma transacción. */
public record CompraAnulada(Long compraId) {}
