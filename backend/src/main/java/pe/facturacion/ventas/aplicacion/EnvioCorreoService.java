package pe.facturacion.ventas.aplicacion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.ventas.dominio.ComprobanteVenta;
import pe.facturacion.ventas.dominio.EnviadorCorreo;
import pe.facturacion.ventas.dominio.EnviadorCorreo.Correo;
import pe.facturacion.ventas.dominio.EnvioCorreo;
import pe.facturacion.ventas.infra.ComprobanteVentaRepository;
import pe.facturacion.ventas.infra.EnvioCorreoRepository;
import pe.facturacion.ventas.infra.TareasCorreoConfig;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Envío de comprobantes por correo. Se programa dentro de la transacción de la emisión y se intenta después
 * del commit, en otro hilo: si el correo falla, la emisión ya está confirmada y el envío queda pendiente con el
 * error, para reenviarlo. Ninguna transacción queda abierta mientras se habla con el servidor SMTP.
 */
@Service
public class EnvioCorreoService {

    /** Evento interno: un envío nuevo, listo para intentarse cuando la transacción se confirme. */
    public record EnvioProgramado(Long envioId) {}

    private static final Logger log = LoggerFactory.getLogger(EnvioCorreoService.class);

    private final EnvioCorreoRepository envios;
    private final ComprobanteVentaRepository comprobantes;
    private final ImpresionVentas impresion;
    private final ConsultaEmpresas empresas;
    private final EnviadorCorreo enviador;
    private final ContextoUsuario contexto;
    private final PoliticaVentas politica;
    private final ApplicationEventPublisher eventos;
    private final TransactionTemplate transaccion;
    private final Clock clock;

    public EnvioCorreoService(EnvioCorreoRepository envios, ComprobanteVentaRepository comprobantes,
                              ImpresionVentas impresion, ConsultaEmpresas empresas, EnviadorCorreo enviador,
                              ContextoUsuario contexto, PoliticaVentas politica, ApplicationEventPublisher eventos,
                              PlatformTransactionManager transacciones, Clock clock) {
        this.envios = envios;
        this.comprobantes = comprobantes;
        this.impresion = impresion;
        this.empresas = empresas;
        this.enviador = enviador;
        this.contexto = contexto;
        this.politica = politica;
        this.eventos = eventos;
        this.transaccion = new TransactionTemplate(transacciones);
        this.clock = clock;
    }

    public boolean configurado() {
        return enviador.configurado();
    }

    /** Dentro de la emisión: el envío se registra con ella y se intenta solo si se confirma. */
    @Transactional(propagation = Propagation.MANDATORY)
    public EnvioCorreo programar(ComprobanteVenta v, String destinatario) {
        EnvioCorreo e = envios.save(EnvioCorreo.programar(v.getId(), destinatario));
        eventos.publishEvent(new EnvioProgramado(e.getId()));
        return e;
    }

    /** Reenviar (o enviar por primera vez) un comprobante emitido. */
    @Transactional
    public EnvioCorreo reenviar(Long comprobanteId, String destinatario) {
        contexto.empresaId();
        politica.comprobarConsulta(contexto.usuario());
        ComprobanteVenta v = comprobantes.findById(comprobanteId).orElseThrow(() -> new NoEncontradoException("Comprobante"));
        return programar(v, destinatario);
    }

    @Transactional(readOnly = true)
    public List<EnvioCorreo> deComprobante(Long comprobanteId) {
        contexto.empresaId();
        politica.comprobarConsulta(contexto.usuario());
        return envios.findByComprobanteIdOrderByIdDesc(comprobanteId);
    }

    @Async(TareasCorreoConfig.EJECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alConfirmarse(EnvioProgramado e) {
        procesar(e.envioId());
    }

    /** Arma el correo en una transacción corta, lo envía sin transacción y anota el resultado en otra. */
    void procesar(Long envioId) {
        Correo correo;
        try {
            correo = transaccion.execute(s -> armar(envioId));
        } catch (RuntimeException ex) {
            log.warn("No se pudo preparar el envío {}: {}", envioId, ex.getMessage());
            anotar(envioId, null, ex);
            return;
        }
        if (correo == null) return;
        try {
            enviador.enviar(correo);
            anotar(envioId, LocalDateTime.now(clock), null);
        } catch (RuntimeException ex) {
            log.warn("Falló el envío {} a {}: {}", envioId, correo.para(), ex.getMessage());
            anotar(envioId, null, ex);
        }
    }

    private Correo armar(Long envioId) {
        EnvioCorreo e = envios.findById(envioId).orElse(null);
        if (e == null || e.getEstado() == EnvioCorreo.Estado.ENVIADO) return null;
        ComprobanteVenta v = comprobantes.findById(e.getComprobanteId())
                .orElseThrow(() -> new NoEncontradoException("Comprobante"));
        var emisor = empresas.emisor(v.getEmpresaId());
        var pdf = impresion.pdf(v);
        String titulo = v.getTipo().descripcion() + " " + v.referencia();
        String texto = "Estimado(a) " + v.getCliente().getNombre() + ":\n\n"
                + "Le enviamos adjunta la " + v.getTipo().descripcion().toLowerCase() + " " + v.referencia()
                + " del " + ImpresionVentas.fechaCorta(v) + ", por " + ImpresionVentas.moneda(v.getTotales().getTotal(), v.getMoneda())
                + ".\n\nAtentamente,\n" + emisor.razonSocial() + "\nRUC " + emisor.ruc();
        return new Correo(e.getDestinatario(), titulo + " — " + emisor.razonSocial(), texto, emisor.email(),
                pdf.nombreArchivo(), pdf.contenido());
    }

    private void anotar(Long envioId, LocalDateTime enviadoEn, RuntimeException error) {
        try {
            transaccion.executeWithoutResult(s -> envios.findById(envioId).ifPresent(e -> {
                if (error == null) e.enviado(enviadoEn);
                else e.fallo(error.getMessage());
            }));
        } catch (RuntimeException ex) {
            log.error("No se pudo anotar el resultado del envío {}", envioId, ex);
        }
    }
}
