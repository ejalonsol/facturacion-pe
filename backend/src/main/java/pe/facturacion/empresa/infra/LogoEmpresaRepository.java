package pe.facturacion.empresa.infra;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.facturacion.empresa.dominio.LogoEmpresa;

/** Tabla global, por id de empresa: quien la usa ya comprobó que puede ver esa empresa. */
public interface LogoEmpresaRepository extends JpaRepository<LogoEmpresa, Long> {
}
