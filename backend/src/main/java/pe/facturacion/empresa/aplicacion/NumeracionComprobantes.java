package pe.facturacion.empresa.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.empresa.dominio.Serie;
import pe.facturacion.empresa.dominio.TipoComprobante;
import pe.facturacion.empresa.infra.SerieRepository;

import java.util.List;
import java.util.Locale;

/** API pública para ventas: las series que se pueden usar y el número de cada emisión. */
@Service
public class NumeracionComprobantes {

    /** Serie activa y el número que tomaría la siguiente emisión (orientativo: lo fija la emisión). */
    public record SerieActiva(TipoComprobante tipo, String serie, long siguiente) {}

    private final SerieRepository series;

    public NumeracionComprobantes(SerieRepository series) {
        this.series = series;
    }

    @Transactional(readOnly = true)
    public List<SerieActiva> activas() {
        return series.findByActivoTrueOrderByTipoAscSerieAsc().stream()
                .map(s -> new SerieActiva(s.getTipo(), s.getSerie(), s.getCorrelativo() + 1))
                .toList();
    }

    /**
     * Asigna el siguiente número con la fila de la serie bloqueada hasta el commit de la emisión:
     * dos emisiones a la vez esperan su turno y nunca repiten número; si la emisión falla, el número no se gasta.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int siguiente(TipoComprobante tipo, String serie) {
        String s = serie == null ? "" : serie.trim().toUpperCase(Locale.ROOT);
        Serie fila = series.paraEmitir(tipo, s).orElseThrow(() -> new ReglaNegocioException(
                "No existe la serie " + s + " de " + tipo.descripcion().toLowerCase(Locale.ROOT) + ": créala en Maestros › Series"));
        return fila.siguienteCorrelativo();
    }
}
