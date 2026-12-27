package pe.facturacion.ventas.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CuotaNueva(BigDecimal monto, LocalDate fechaVencimiento) {}
