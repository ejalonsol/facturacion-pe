package pe.facturacion.empresa.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.empresa.dominio.Empresa;
import pe.facturacion.empresa.infra.EmpresaRepository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * API pública del módulo para el resto de la aplicación (usuarios, sesión).
 * No aplica permisos: quien la usa ya decidió que el usuario puede ver esos datos.
 */
@Service
@Transactional(readOnly = true)
public class ConsultaEmpresas {

    private final EmpresaRepository empresas;

    public ConsultaEmpresas(EmpresaRepository empresas) {
        this.empresas = empresas;
    }

    public Map<Long, EmpresaResumen> resumenes(Collection<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return empresas.findAllById(ids).stream()
                .map(ConsultaEmpresas::resumen)
                .collect(Collectors.toMap(EmpresaResumen::id, Function.identity()));
    }

    public List<EmpresaResumen> activas() {
        return empresas.findByActivoTrueOrderByRazonSocial().stream().map(ConsultaEmpresas::resumen).toList();
    }

    /** Porcentaje con que la compra propone el precio de venta (ver catalogo.dominio.PrecioVenta). */
    public BigDecimal margenVenta(Long empresaId) {
        return empresas.findById(empresaId).map(Empresa::getMargenVenta)
                .orElseThrow(() -> new NoEncontradoException("Empresa"));
    }

    public boolean existe(Long id) {
        return empresas.existsById(id);
    }

    public boolean estaActiva(Long id) {
        return empresas.findById(id).map(Empresa::isActivo).orElse(false);
    }

    private static EmpresaResumen resumen(Empresa e) {
        return new EmpresaResumen(e.getId(), e.getRuc().numero(), e.getRazonSocial(), e.getNombreComercial(),
                e.isActivo());
    }
}
