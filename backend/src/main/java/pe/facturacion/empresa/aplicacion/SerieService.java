package pe.facturacion.empresa.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.dominio.Serie;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.empresa.infra.SerieRepository;

import java.util.List;

/** Series de comprobantes de la empresa activa. Todos las ven; solo los administradores las configuran. */
@Service
public class SerieService {

    private final SerieRepository series;
    private final ContextoUsuario contexto;
    private final PoliticaEmpresa politica;

    public SerieService(SerieRepository series, ContextoUsuario contexto, PoliticaEmpresa politica) {
        this.series = series;
        this.contexto = contexto;
        this.politica = politica;
    }

    @Transactional(readOnly = true)
    public List<Serie> listar() {
        contexto.empresaId();
        return series.findAllByOrderByTipoAscSerieAsc();
    }

    @Transactional
    public Serie crear(TipoComprobante tipo, String serie, long ultimoCorrelativo) {
        configurar();
        Serie s = Serie.registrar(tipo, serie, ultimoCorrelativo);
        if (series.existsByTipoAndSerie(s.getTipo(), s.getSerie())) {
            throw new ConflictoException("Esa serie ya existe para ese tipo de comprobante");
        }
        return series.save(s);
    }

    /** La serie y su correlativo no se editan: solo se activa o desactiva. */
    @Transactional
    public Serie cambiarEstado(Long id, Long version, boolean activo) {
        configurar();
        Serie s = series.findById(id).orElseThrow(() -> new NoEncontradoException("Serie"));
        s.comprobarVersion(version);
        if (activo) s.activar();
        else s.desactivar();
        return s;
    }

    private void configurar() {
        contexto.empresaId();
        politica.comprobarConfiguracion(contexto.usuario());
    }
}
