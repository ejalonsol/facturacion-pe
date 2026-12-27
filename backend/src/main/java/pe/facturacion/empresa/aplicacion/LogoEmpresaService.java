package pe.facturacion.empresa.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.dominio.ValidadorImagen;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.empresa.dominio.LogoEmpresa;
import pe.facturacion.empresa.infra.LogoEmpresaRepository;

import java.time.Clock;
import java.time.LocalDateTime;

/** Logo de la empresa: lo sube, ve y quita quien la administra. */
@Service
public class LogoEmpresaService {

    public record Archivo(String tipoMime, String sha256, byte[] contenido) {}

    private final LogoEmpresaRepository logos;
    private final ContextoUsuario contexto;
    private final PoliticaEmpresa politica;
    private final Clock clock;

    public LogoEmpresaService(LogoEmpresaRepository logos, ContextoUsuario contexto, PoliticaEmpresa politica, Clock clock) {
        this.logos = logos;
        this.contexto = contexto;
        this.politica = politica;
        this.clock = clock;
    }

    @Transactional
    public void subir(Long empresaId, String nombreArchivo, byte[] bytes) {
        politica.comprobarAdministrar(contexto.usuario(), empresaId);
        var imagen = ValidadorImagen.validar(nombreArchivo, bytes);
        LocalDateTime ahora = LocalDateTime.now(clock);
        logos.findById(empresaId).ifPresentOrElse(
                l -> l.reemplazar(imagen, ahora),
                () -> logos.save(LogoEmpresa.de(empresaId, imagen, ahora)));
    }

    @Transactional(readOnly = true)
    public Archivo obtener(Long empresaId) {
        politica.comprobarAdministrar(contexto.usuario(), empresaId);
        LogoEmpresa l = logos.findById(empresaId).orElseThrow(() -> new NoEncontradoException("Logo"));
        return new Archivo(l.getTipoMime(), l.getSha256(), l.getContenido());
    }

    @Transactional
    public void quitar(Long empresaId) {
        politica.comprobarAdministrar(contexto.usuario(), empresaId);
        logos.deleteById(empresaId);
    }
}
