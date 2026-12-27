package pe.facturacion.ventas.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.dominio.Igv;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas.Emisor;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.ventas.dominio.ClienteComprobante;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.dominio.Cotizacion;
import pe.facturacion.ventas.dominio.DetalleLinea;
import pe.facturacion.ventas.dominio.Detraccion;
import pe.facturacion.ventas.dominio.DocumentoImprimible;
import pe.facturacion.ventas.dominio.DocumentoImprimible.Dato;
import pe.facturacion.ventas.dominio.DocumentoImprimible.Fila;
import pe.facturacion.ventas.dominio.EstadoComprobante;
import pe.facturacion.ventas.dominio.EstadoCotizacion;
import pe.facturacion.common.dominio.FormaPago;
import pe.facturacion.ventas.dominio.GeneradorPdf;
import pe.facturacion.ventas.dominio.MontoEnLetras;
import pe.facturacion.ventas.dominio.Totales;
import pe.facturacion.ventas.infra.ComprobanteVentaRepository;
import pe.facturacion.ventas.infra.CotizacionRepository;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** PDF de comprobantes y cotizaciones: arma el documento con sus textos y lo pasa al {@link GeneradorPdf}. */
@Service
public class ImpresionVentas {

    public record Pdf(String nombreArchivo, byte[] contenido) {}

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ComprobanteVentaRepository comprobantes;
    private final CotizacionRepository cotizaciones;
    private final ConsultaEmpresas empresas;
    private final GeneradorPdf generador;
    private final ContextoUsuario contexto;
    private final PoliticaVentas politica;

    public ImpresionVentas(ComprobanteVentaRepository comprobantes, CotizacionRepository cotizaciones,
                           ConsultaEmpresas empresas, GeneradorPdf generador, ContextoUsuario contexto,
                           PoliticaVentas politica) {
        this.comprobantes = comprobantes;
        this.cotizaciones = cotizaciones;
        this.empresas = empresas;
        this.generador = generador;
        this.contexto = contexto;
        this.politica = politica;
    }

    @Transactional(readOnly = true)
    public Pdf comprobante(Long id) {
        contexto.empresaId();
        politica.comprobarConsulta(contexto.usuario());
        return pdf(buscar(id));
    }

    @Transactional(readOnly = true)
    public Pdf cotizacion(Long id) {
        Long empresaId = contexto.empresaId();
        politica.comprobarCotizaciones(contexto.usuario());
        Cotizacion c = cotizaciones.findById(id).orElseThrow(() -> new NoEncontradoException("Cotización"));
        List<Dato> datos = new ArrayList<>();
        datos.add(new Dato("Fecha", c.getFecha().format(DIA)));
        datos.add(new Dato("Válida hasta", c.getValidaHasta().format(DIA)));
        cliente(datos, c.getCliente());
        datos.add(new Dato("Moneda", c.getMoneda().descripcion()));
        List<String> leyendas = new ArrayList<>();
        if (c.getObservacion() != null) leyendas.add("Observación: " + c.getObservacion());
        leyendas.add("Precios con IGV incluido. Esta cotización no es un comprobante de pago.");
        var doc = new DocumentoImprimible(emisor(empresaId), empresas.logo(empresaId).orElse(null), "COTIZACIÓN",
                c.referencia(), datos, filas(c.getLineas().stream().map(l -> l.getDetalle()).toList()),
                totales(c.getTotales(), c.getMoneda(), null, null), MontoEnLetras.de(c.getTotales().getTotal(), c.getMoneda()),
                List.of(), leyendas, c.getEstado() == EstadoCotizacion.ANULADA);
        return new Pdf(c.referencia() + ".pdf", generador.generar(doc));
    }

    /** Sin comprobar permisos: lo usa también el envío por correo, que ya los comprobó al programarse. */
    Pdf pdf(ComprobanteVenta v) {
        Long empresaId = v.getEmpresaId();
        List<Dato> datos = new ArrayList<>();
        datos.add(new Dato("Fecha de emisión", v.getFechaEmision().format(DIA)));
        cliente(datos, v.getCliente());
        datos.add(new Dato("Moneda", v.getMoneda().descripcion()));
        if (v.getMoneda() != Moneda.SOLES) datos.add(new Dato("Tipo de cambio", v.getTipoCambio().toPlainString()));
        if (!v.esNota()) datos.add(new Dato("Forma de pago", v.getFormaPago() == FormaPago.CREDITO ? "Crédito" : "Contado"));
        List<String> leyendas = new ArrayList<>();
        if (v.esNota()) leyendas.add(referencia(v));
        Detraccion d = v.getDetraccion();
        if (d != null) {
            leyendas.add("Operación sujeta al Sistema de Pago de Obligaciones Tributarias con el Gobierno Central (SPOT). "
                    + "Bien o servicio: " + d.getCodigo().codigo() + " " + d.getCodigo().descripcion() + ". Detracción "
                    + d.getPorcentaje().stripTrailingZeros().toPlainString() + " %: " + moneda(d.getMonto(), Moneda.SOLES)
                    + ". Cuenta en el Banco de la Nación: " + d.getCuenta() + ".");
        }
        if (v.getObservacion() != null) leyendas.add("Observación: " + v.getObservacion());
        if (v.getEstado() == EstadoComprobante.ANULADO) leyendas.add("ANULADO: " + v.getMotivoAnulacion());
        leyendas.add("Representación impresa del comprobante. El envío electrónico a SUNAT aún no está habilitado en este sistema.");
        List<Dato> cuotas = v.getCuotas().stream()
                .map(c -> new Dato(c.getFechaVencimiento().format(DIA), moneda(c.getMonto(), v.getMoneda()))).toList();
        var doc = new DocumentoImprimible(emisor(empresaId), empresas.logo(empresaId).orElse(null), titulo(v.getTipo()),
                v.referencia(), datos, filas(v.getLineas().stream().map(l -> l.getDetalle()).toList()),
                totales(v.getTotales(), v.getMoneda(), d, v.getMontoNeto()), MontoEnLetras.de(v.getTotales().getTotal(), v.getMoneda()),
                cuotas, leyendas, v.getEstado() == EstadoComprobante.ANULADO);
        return new Pdf(v.getSerie() + "-" + v.getNumero() + ".pdf", generador.generar(doc));
    }

    private String referencia(ComprobanteVenta nota) {
        ComprobanteVenta o = comprobantes.findById(nota.getReferenciaId()).orElseThrow(() -> new NoEncontradoException("Comprobante"));
        String motivo = nota.getMotivoCredito() != null
                ? nota.getMotivoCredito().codigo() + " " + nota.getMotivoCredito().descripcion()
                : nota.getMotivoDebito().codigo() + " " + nota.getMotivoDebito().descripcion();
        return "Documento que modifica: " + o.getTipo().descripcion() + " " + o.referencia() + " del "
                + o.getFechaEmision().format(DIA) + ". Motivo: " + motivo + ". Sustento: " + nota.getSustento();
    }

    private DocumentoImprimible.Emisor emisor(Long empresaId) {
        Emisor e = empresas.emisor(empresaId);
        return new DocumentoImprimible.Emisor(e.ruc(), e.razonSocial(), e.nombreComercial(), e.direccion(), e.telefono(), e.email());
    }

    private static void cliente(List<Dato> datos, ClienteComprobante c) {
        datos.add(new Dato("Cliente", c.getNombre()));
        if (c.tieneDocumento()) datos.add(new Dato(c.getTipoDocumento().descripcion(), c.getDocumento()));
        if (c.getDireccion() != null) datos.add(new Dato("Dirección", c.getDireccion()));
    }

    private static List<Fila> filas(List<DetalleLinea> lineas) {
        return lineas.stream().map(l -> new Fila(cantidad(l.getCantidad()), l.getUnidad(), l.getCodigo(), l.getDescripcion(),
                precio(l.getPrecioUnitario()), numero(l.getImporte()))).toList();
    }

    private static List<Dato> totales(Totales t, Moneda m, Detraccion d, BigDecimal neto) {
        List<Dato> r = new ArrayList<>();
        r.add(new Dato("Op. gravadas", moneda(t.getOpGravadas(), m)));
        if (t.getOpExoneradas().signum() != 0) r.add(new Dato("Op. exoneradas", moneda(t.getOpExoneradas(), m)));
        if (t.getOpInafectas().signum() != 0) r.add(new Dato("Op. inafectas", moneda(t.getOpInafectas(), m)));
        if (t.getOpExportacion().signum() != 0) r.add(new Dato("Exportación", moneda(t.getOpExportacion(), m)));
        r.add(new Dato("IGV " + Igv.TASA.movePointRight(2).stripTrailingZeros().toPlainString() + " %", moneda(t.getIgv(), m)));
        if (d != null) {
            r.add(new Dato("Importe total", moneda(t.getTotal(), m)));
            r.add(new Dato("Detracción", moneda(d.getMonto(), Moneda.SOLES)));
            r.add(new Dato("Neto a pagar", moneda(neto, m)));
        } else {
            r.add(new Dato("Importe total", moneda(t.getTotal(), m)));
        }
        return r;
    }

    static String titulo(TipoComprobante t) {
        return switch (t) {
            case FACTURA -> "FACTURA";
            case BOLETA -> "BOLETA DE VENTA";
            case NOTA_CREDITO -> "NOTA DE CRÉDITO";
            case NOTA_DEBITO -> "NOTA DE DÉBITO";
        };
    }

    static String fechaCorta(ComprobanteVenta v) {
        return v.getFechaEmision().format(DIA);
    }

    static String moneda(BigDecimal v, Moneda m) {
        return (m == Moneda.DOLARES ? "US$ " : "S/ ") + numero(v);
    }

    static String numero(BigDecimal v) {
        return String.format(Locale.US, "%,.2f", v);
    }

    private static String cantidad(BigDecimal v) {
        return v.stripTrailingZeros().toPlainString();
    }

    /** Precio unitario: 2 decimales, o los que tenga si son más. */
    private static String precio(BigDecimal v) {
        BigDecimal p = v.stripTrailingZeros();
        return p.scale() <= 2 ? numero(v) : String.format(Locale.US, "%,." + p.scale() + "f", p);
    }

    private ComprobanteVenta buscar(Long id) {
        return comprobantes.findById(id).orElseThrow(() -> new NoEncontradoException("Comprobante"));
    }
}
