package pe.facturacion.ventas.infra;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.facturacion.ventas.dominio.EnvioCorreo;

import java.util.List;

/** Filtrado por la empresa activa (@TenantId). */
public interface EnvioCorreoRepository extends JpaRepository<EnvioCorreo, Long> {

    List<EnvioCorreo> findByComprobanteIdOrderByIdDesc(Long comprobanteId);
}
