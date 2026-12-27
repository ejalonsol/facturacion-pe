package pe.facturacion.catalogo.infra;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.facturacion.catalogo.dominio.ImagenContenido;

public interface ImagenContenidoRepository extends JpaRepository<ImagenContenido, Long> {}
