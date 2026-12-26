package pe.facturacion.empresa.aplicacion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.dominio.Ruc;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.common.seguridad.UsuarioActual;
import pe.facturacion.empresa.dominio.DatosEmpresa;
import pe.facturacion.empresa.dominio.Empresa;
import pe.facturacion.empresa.infra.EmpresaRepository;

/** Casos de uso de gestión de empresas. Los permisos los decide {@link PoliticaEmpresa}. */
@Service
public class EmpresaService {

    private final EmpresaRepository empresas;
    private final ContextoUsuario contexto;
    private final PoliticaEmpresa politica;

    public EmpresaService(EmpresaRepository empresas, ContextoUsuario contexto, PoliticaEmpresa politica) {
        this.empresas = empresas;
        this.contexto = contexto;
        this.politica = politica;
    }

    @Transactional(readOnly = true)
    public Page<Empresa> listar(String q, Pageable pageable) {
        politica.comprobarGestionGlobal(contexto.usuario());
        return empresas.buscar(Textos.patronBusqueda(q), pageable);
    }

    @Transactional(readOnly = true)
    public Empresa obtener(Long id) {
        politica.comprobarAdministrar(contexto.usuario(), id);
        return buscar(id);
    }

    @Transactional
    public Empresa crear(String ruc, DatosEmpresa datos) {
        politica.comprobarGestionGlobal(contexto.usuario());
        Ruc r = Ruc.de(ruc);
        if (empresas.existsByRucNumero(r.numero())) throw new ConflictoException("Ya existe una empresa con ese RUC");
        return empresas.save(Empresa.registrar(r, datos));
    }

    /**
     * @param version versión que el cliente editó; si ya cambió, responde conflicto
     * @param activo  null deja el estado como está
     */
    @Transactional
    public Empresa actualizar(Long id, Long version, String ruc, DatosEmpresa datos, Boolean activo) {
        UsuarioActual u = contexto.usuario();
        politica.comprobarAdministrar(u, id);
        Empresa e = buscar(id);
        e.comprobarVersion(version);
        Ruc nuevo = Ruc.de(ruc);
        if (!e.getRuc().equals(nuevo)) {
            politica.comprobarCambioRuc(u);
            if (empresas.existsByRucNumeroAndIdNot(nuevo.numero(), id)) {
                throw new ConflictoException("Ya existe una empresa con ese RUC");
            }
            e.cambiarRuc(nuevo);
        }
        if (activo != null && activo != e.isActivo()) {
            politica.comprobarCambioEstado(u);
            if (activo) e.activar();
            else e.desactivar();
        }
        e.actualizarDatos(datos);
        return e;
    }

    private Empresa buscar(Long id) {
        return empresas.findById(id).orElseThrow(() -> new NoEncontradoException("Empresa"));
    }
}
