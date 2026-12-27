package pe.facturacion.tesoreria.infra;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.common.dominio.Moneda;
import pe.facturacion.tesoreria.dominio.Cuenta;
import pe.facturacion.tesoreria.dominio.EstadoCuenta;
import pe.facturacion.tesoreria.dominio.TipoAbono;
import pe.facturacion.tesoreria.dominio.TipoCuenta;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Filtrado por la empresa activa (@TenantId). */
public interface CuentaRepository extends JpaRepository<Cuenta, Long> {

    /** SELECT ... FOR UPDATE, en orden de id: dos cobros a la vez no pasan del saldo ni se bloquean entre sí. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cuenta c where c.id in :ids order by c.id")
    List<Cuenta> paraActualizar(@Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cuenta c where c.tipo = :tipo and c.origenId = :origen")
    Optional<Cuenta> deOrigenParaActualizar(@Param("tipo") TipoCuenta tipo, @Param("origen") Long origen);

    /** La cuenta a la que abona una nota de crédito. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cuenta c join c.abonos a where a.tipo = :tipo and a.origenId = :origen")
    List<Cuenta> conAbono(@Param("tipo") TipoAbono tipo, @Param("origen") Long origen);

    /** @param pendientes true: solo vigentes con saldo; null: todas */
    @Query("""
            select c from Cuenta c
            where c.tipo = :tipo
              and (:q is null or lower(c.terceroNombre) like :q or c.terceroDocumento like :q
                   or lower(c.referencia) like :q)
              and (:documento is null or c.terceroDocumento = :documento)
              and (:moneda is null or c.moneda = :moneda)
              and (:pendientes is null or (c.estado = pe.facturacion.tesoreria.dominio.EstadoCuenta.VIGENTE
                                           and c.importe > c.abonado))
            order by c.fechaEmision desc, c.id desc
            """)
    Page<Cuenta> buscar(@Param("tipo") TipoCuenta tipo, @Param("q") String q, @Param("documento") String documento,
                        @Param("moneda") Moneda moneda, @Param("pendientes") Boolean pendientes, Pageable pageable);

    /** Vigentes con saldo pendiente, con sus vencimientos, para la antigüedad de saldos. */
    @Query("""
            select distinct c from Cuenta c left join fetch c.vencimientos
            where c.tipo = :tipo and c.estado = :estado and c.importe > c.abonado
            """)
    List<Cuenta> pendientes(@Param("tipo") TipoCuenta tipo, @Param("estado") EstadoCuenta estado);

}
