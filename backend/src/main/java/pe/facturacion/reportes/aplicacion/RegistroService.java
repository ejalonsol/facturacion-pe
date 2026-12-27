package pe.facturacion.reportes.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.compras.aplicacion.ConsultaCompras;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.reportes.dominio.GeneradorHoja;
import pe.facturacion.reportes.dominio.RegistroCompras;
import pe.facturacion.reportes.dominio.RegistroVentas;
import pe.facturacion.ventas.aplicacion.ConsultaVentas;

import java.time.Clock;
import java.time.YearMonth;

/** Registro de Ventas 14.1 y Registro de Compras 8.1 de un mes, para verlos o descargarlos en Excel. */
@Service
public class RegistroService {

    /** Un archivo para descargar. */
    public record Archivo(String nombre, byte[] contenido) {}

    private final ConsultaVentas ventas;
    private final ConsultaCompras compras;
    private final ConsultaEmpresas empresas;
    private final GeneradorHoja hojas;
    private final ContextoUsuario contexto;
    private final PoliticaReportes politica;
    private final Clock clock;

    public RegistroService(ConsultaVentas ventas, ConsultaCompras compras, ConsultaEmpresas empresas, GeneradorHoja hojas,
                           ContextoUsuario contexto, PoliticaReportes politica, Clock clock) {
        this.ventas = ventas;
        this.compras = compras;
        this.empresas = empresas;
        this.hojas = hojas;
        this.contexto = contexto;
        this.politica = politica;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RegistroVentas.Resultado ventas(YearMonth periodo) {
        permitir(periodo);
        ConsultaVentas.Periodo p = ventas.delPeriodo(periodo.atDay(1), periodo.atEndOfMonth());
        return RegistroVentas.de(periodo, p.comprobantes(), p.referencias());
    }

    @Transactional(readOnly = true)
    public RegistroCompras.Resultado compras(YearMonth periodo) {
        permitir(periodo);
        return RegistroCompras.de(periodo, compras.delPeriodo(periodo.atDay(1), periodo.atEndOfMonth()));
    }

    @Transactional(readOnly = true)
    public Archivo ventasExcel(YearMonth periodo) {
        var e = empresas.emisor(contexto.empresaId());
        return new Archivo(nombre("RegistroVentas", e.ruc(), periodo),
                hojas.xlsx(RegistroVentas.hoja(ventas(periodo), e.ruc(), e.razonSocial())));
    }

    @Transactional(readOnly = true)
    public Archivo comprasExcel(YearMonth periodo) {
        var e = empresas.emisor(contexto.empresaId());
        return new Archivo(nombre("RegistroCompras", e.ruc(), periodo),
                hojas.xlsx(RegistroCompras.hoja(compras(periodo), e.ruc(), e.razonSocial())));
    }

    private void permitir(YearMonth periodo) {
        contexto.empresaId();
        politica.comprobarRegistros(contexto.usuario());
        if (periodo == null) throw new ReglaNegocioException("Indica el período (año y mes)");
        if (periodo.isAfter(YearMonth.now(clock))) throw new ReglaNegocioException("El período no puede ser futuro");
    }

    private static String nombre(String registro, String ruc, YearMonth periodo) {
        return registro + "_" + ruc + "_" + periodo.toString().replace("-", "") + ".xlsx";
    }
}
