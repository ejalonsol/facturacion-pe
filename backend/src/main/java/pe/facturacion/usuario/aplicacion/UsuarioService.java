package pe.facturacion.usuario.aplicacion;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.common.dominio.Textos;
import pe.facturacion.common.error.ConflictoException;
import pe.facturacion.common.error.NoEncontradoException;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;
import pe.facturacion.common.seguridad.Rol;
import pe.facturacion.common.seguridad.UsuarioActual;
import pe.facturacion.empresa.aplicacion.ConsultaEmpresas;
import pe.facturacion.empresa.aplicacion.EmpresaResumen;
import pe.facturacion.usuario.aplicacion.DatosUsuario.AsignacionRol;
import pe.facturacion.usuario.dominio.CredencialesRevocadas;
import pe.facturacion.usuario.dominio.Usuario;
import pe.facturacion.usuario.dominio.UsuarioEmpresa;
import pe.facturacion.usuario.infra.UsuarioEmpresaRepository;
import pe.facturacion.usuario.infra.UsuarioRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Casos de uso de gestión de usuarios. Los permisos los decide {@link PoliticaGestionUsuarios}. */
@Service
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final UsuarioEmpresaRepository accesos;
    private final ConsultaEmpresas empresas;
    private final PasswordEncoder encoder;
    private final ContextoUsuario contexto;
    private final PoliticaGestionUsuarios politica;
    private final ApplicationEventPublisher eventos;

    public UsuarioService(UsuarioRepository usuarios, UsuarioEmpresaRepository accesos, ConsultaEmpresas empresas,
                          PasswordEncoder encoder, ContextoUsuario contexto, PoliticaGestionUsuarios politica,
                          ApplicationEventPublisher eventos) {
        this.usuarios = usuarios;
        this.accesos = accesos;
        this.empresas = empresas;
        this.encoder = encoder;
        this.contexto = contexto;
        this.politica = politica;
        this.eventos = eventos;
    }

    @Transactional(readOnly = true)
    public Page<UsuarioDetalle> listar(String q, Pageable pageable) {
        UsuarioActual yo = gestor();
        String patron = Textos.patronBusqueda(q);
        Page<Usuario> pagina = yo.superadmin()
                ? usuarios.buscar(patron, pageable)
                : usuarios.buscarEnEmpresa(yo.empresaId(), patron, pageable);
        return new PageImpl<>(detalles(pagina.getContent(), yo), pagina.getPageable(), pagina.getTotalElements());
    }

    @Transactional(readOnly = true)
    public UsuarioDetalle obtener(Long id) {
        UsuarioActual yo = gestor();
        Usuario u = buscar(id);
        comprobarAlcance(yo, u);
        return detalle(u, yo);
    }

    @Transactional
    public UsuarioDetalle crear(DatosUsuario d) {
        UsuarioActual yo = gestor();
        String email = Usuario.normalizarEmail(d.email());
        if (usuarios.existsByEmailIgnoreCase(email)) throw new ConflictoException("Ya existe un usuario con ese email");
        Usuario.validarClave(d.password());
        boolean superadmin = Boolean.TRUE.equals(d.superadmin());
        if (superadmin) politica.comprobarCrearSuperadmin(yo);

        Map<Long, Rol> nuevos = accesosPermitidos(yo, d.accesos());
        if (!superadmin && nuevos.isEmpty()) throw new ReglaNegocioException("Asigna al menos una empresa con su rol");

        Usuario u = Usuario.crear(d.nombre(), email, encoder.encode(d.password()), superadmin);
        if (Boolean.FALSE.equals(d.activo())) u.desactivar();
        usuarios.save(u);
        nuevos.forEach((empresaId, rol) -> accesos.save(new UsuarioEmpresa(u, empresaId, rol)));
        return detalle(u, yo);
    }

    @Transactional
    public UsuarioDetalle actualizar(Long id, DatosUsuario d) {
        UsuarioActual yo = gestor();
        Usuario u = buscar(id);
        comprobarAlcance(yo, u);
        u.comprobarVersion(d.version());
        boolean soyYo = u.getId().equals(yo.id());

        String email = Usuario.normalizarEmail(d.email());
        if (usuarios.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new ConflictoException("Ya existe un usuario con ese email");
        }
        boolean activo = d.activo() == null ? u.isActivo() : d.activo();
        boolean superadmin = d.superadmin() == null ? u.isSuperadmin() : d.superadmin();
        if (!activo) politica.comprobarDesactivacion(soyYo);
        if (superadmin != u.isSuperadmin()) politica.comprobarCambioSuperadmin(yo, soyYo);

        u.actualizarDatos(d.nombre(), email);
        if (activo) u.activar();
        else u.desactivar();
        u.definirSuperadmin(superadmin);

        boolean revocarSesiones = !activo;
        if (d.password() != null && !d.password().isBlank()) {
            Usuario.validarClave(d.password());
            String cifrada = encoder.encode(d.password());
            if (soyYo) u.cambiarClave(cifrada);
            else u.restablecerClave(cifrada);
            revocarSesiones = true;
        }

        reemplazarAccesos(yo, u, accesosPermitidos(yo, d.accesos()), soyYo);
        if (revocarSesiones && !soyYo) eventos.publishEvent(new CredencialesRevocadas(u.getId()));
        return detalle(u, yo);
    }

    /**
     * Superadministrador: la lista sustituye todos los accesos del usuario.
     * ADMIN: solo se toca el acceso a la empresa activa (se pone, cambia o quita).
     */
    private void reemplazarAccesos(UsuarioActual yo, Usuario u, Map<Long, Rol> nuevos, boolean soyYo) {
        for (UsuarioEmpresa ue : accesos.findByUsuarioId(u.getId())) {
            if (!yo.alcanza(ue.getEmpresaId())) continue; // fuera de su alcance
            Rol rol = nuevos.remove(ue.getEmpresaId());
            politica.comprobarCambioDeRol(yo, soyYo, ue.getRol(), rol);
            if (rol == null) accesos.delete(ue);
            else ue.cambiarRol(rol);
        }
        nuevos.forEach((empresaId, rol) -> accesos.save(new UsuarioEmpresa(u, empresaId, rol)));
        if (!u.isSuperadmin() && accesos.findByUsuarioId(u.getId()).isEmpty()) {
            throw new ReglaNegocioException("El usuario debe tener al menos una empresa con su rol. "
                    + "Si ya no debe entrar, desactívalo.");
        }
    }

    /** Filtra y valida los accesos pedidos según lo que puede asignar quien hace la petición. */
    private Map<Long, Rol> accesosPermitidos(UsuarioActual yo, List<AsignacionRol> pedidos) {
        Map<Long, Rol> res = new LinkedHashMap<>();
        if (pedidos == null) return res;
        for (AsignacionRol a : pedidos) {
            if (a == null || a.empresaId() == null || a.rol() == null) continue;
            politica.comprobarEmpresaAsignable(yo, a.empresaId());
            if (!empresas.existe(a.empresaId())) {
                throw new ReglaNegocioException("La empresa " + a.empresaId() + " no existe");
            }
            res.put(a.empresaId(), a.rol());
        }
        return res;
    }

    private void comprobarAlcance(UsuarioActual yo, Usuario u) {
        boolean enEmpresaActiva = yo.empresaId() != null
                && accesos.findByUsuarioIdAndEmpresaId(u.getId(), yo.empresaId()).isPresent();
        politica.comprobarAlcance(yo, u, enEmpresaActiva);
    }

    private UsuarioActual gestor() {
        UsuarioActual yo = contexto.usuario();
        politica.comprobarGestor(yo);
        return yo;
    }

    private UsuarioDetalle detalle(Usuario u, UsuarioActual yo) {
        return detalles(List.of(u), yo).get(0);
    }

    /** Detalle de varios usuarios con dos consultas en total, no dos por usuario. */
    private List<UsuarioDetalle> detalles(List<Usuario> lista, UsuarioActual yo) {
        if (lista.isEmpty()) return List.of();
        List<UsuarioEmpresa> visibles = accesos.findByUsuarioIdIn(lista.stream().map(Usuario::getId).toList())
                .stream().filter(ue -> yo.alcanza(ue.getEmpresaId())).toList();
        Set<Long> empresaIds = visibles.stream().map(UsuarioEmpresa::getEmpresaId).collect(Collectors.toSet());
        Map<Long, EmpresaResumen> resumenes = empresas.resumenes(empresaIds);
        Map<Long, List<AccesoDetalle>> porUsuario = visibles.stream()
                .filter(ue -> resumenes.containsKey(ue.getEmpresaId()))
                .collect(Collectors.groupingBy(ue -> ue.getUsuario().getId(),
                        Collectors.mapping(ue -> AccesoDetalle.de(resumenes.get(ue.getEmpresaId()), ue.getRol()),
                                Collectors.toList())));
        return lista.stream()
                .map(u -> new UsuarioDetalle(u, porUsuario.getOrDefault(u.getId(), List.of()).stream()
                        .sorted(AccesoDetalle.POR_RAZON_SOCIAL).toList()))
                .toList();
    }

    private Usuario buscar(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new NoEncontradoException("Usuario"));
    }
}
