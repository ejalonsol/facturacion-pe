package pe.facturacion.common;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

public record PageResponse<T>(List<T> content, long totalElements, int page, int size, int totalPages) {

    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(),
                page.getTotalElements(), page.getNumber(), page.getSize(), page.getTotalPages());
    }

    /** Convierte el texto de búsqueda en patrón LIKE en minúsculas, o null si está vacío. */
    public static String patron(String q) {
        if (q == null || q.isBlank()) return null;
        return "%" + q.trim().toLowerCase() + "%";
    }
}
