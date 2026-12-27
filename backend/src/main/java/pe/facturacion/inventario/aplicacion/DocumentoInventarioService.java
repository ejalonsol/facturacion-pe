package pe.facturacion.inventario.aplicacion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.inventario.dominio.DocumentoInventario;
import pe.facturacion.inventario.dominio.OperacionInventario;
import pe.facturacion.inventario.dominio.Sentido;
import pe.facturacion.inventario.dominio.TipoDocumentoInventario;
import pe.facturacion.inventario.infra.DocumentoInventarioRepository;

import java.time.LocalDate;
import java.util.List;

/** Ajustes y transferencias de la empresa activa. Los registra y anula Almacén. */
@Service
public class DocumentoInventarioService {

    private final DocumentoInventarioRepository documentos;
    private final MotorInventario motor;
    private final ContextoUsuario contexto;
    private final PoliticaInventario politica;

    public DocumentoInventarioService(DocumentoInventarioRepository documentos, MotorInventario motor,
                                      ContextoUsuario contexto, PoliticaInventario politica) {
        this.documentos = documentos;
        this.motor = motor;
        this.contexto = contexto;
        this.politica = politica;
    }

    @Transactional(readOnly = true)
    public Page<DocumentoInventario> listar(TipoDocumentoInventario tipo, Long almacenId, Pageable pageable) {
        consultar();
        return documentos.buscar(tipo, almacenId, pageable);
    }

    @Transactional(readOnly = true)
    public DocumentoInventario obtener(Long id) {
        consultar();
        DocumentoInventario d = buscar(id);
        d.getLineas(); // dentro de la transacción
        return d;
    }

    @Transactional
    public DocumentoInventario registrarAjuste(LocalDate fecha, Long almacenId, OperacionInventario operacion,
                                               Sentido sentido, String observacion, List<DocumentoInventario.Linea> lineas) {
        editar();
        DocumentoInventario d = documentos.save(DocumentoInventario.ajuste(fecha, almacenId, operacion, sentido, observacion, lineas));
        List<MotorInventario.Linea> ls = lineas(d);
        if (sentido == Sentido.ENTRADA) {
            motor.entradas(almacenId, fecha, operacion, d.origen(), d.getId(), d.referencia(), ls);
        } else {
            motor.salidas(almacenId, fecha, operacion, d.origen(), d.getId(), d.referencia(), ls);
        }
        return d;
    }

    @Transactional
    public DocumentoInventario registrarTransferencia(LocalDate fecha, Long origenId, Long destinoId, String observacion,
                                                      List<DocumentoInventario.Linea> lineas) {
        editar();
        DocumentoInventario d = documentos.save(DocumentoInventario.transferencia(fecha, origenId, destinoId, observacion, lineas));
        motor.transferencia(origenId, destinoId, fecha, d.getId(), d.referencia(), lineas(d));
        return d;
    }

    @Transactional
    public DocumentoInventario anular(Long id, Long version, String motivo) {
        editar();
        DocumentoInventario d = buscar(id);
        d.comprobarVersion(version);
        d.anular(motivo);
        motor.anular(d.origen(), d.getId());
        return d;
    }

    private static List<MotorInventario.Linea> lineas(DocumentoInventario d) {
        return d.getLineas().stream()
                .map(l -> new MotorInventario.Linea(l.getProductoId(), l.getCantidad(), l.getCostoUnitario()))
                .toList();
    }

    private DocumentoInventario buscar(Long id) {
        return documentos.findById(id).orElseThrow(() -> new NoEncontradoException("Documento de inventario"));
    }

    private void consultar() {
        contexto.empresaId();
        politica.comprobarConsultaValorizada(contexto.usuario());
    }

    private void editar() {
        contexto.empresaId();
        politica.comprobarDocumentos(contexto.usuario());
    }
}
