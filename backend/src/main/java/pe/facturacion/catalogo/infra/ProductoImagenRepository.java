package pe.facturacion.catalogo.infra;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.facturacion.catalogo.dominio.ProductoImagen;

import java.util.Collection;
import java.util.List;

public interface ProductoImagenRepository extends JpaRepository<ProductoImagen, Long> {

    interface Principal {
        Long getProductoId();
        Long getImagenId();
    }

    /** Imagen principal de cada producto de una página, en una sola consulta y sin contenido. */
    @Query("""
            select i.producto.id as productoId, i.id as imagenId from ProductoImagen i
            where i.producto.id in :productos and i.orden = 1
            """)
    List<Principal> principales(@Param("productos") Collection<Long> productos);
}
