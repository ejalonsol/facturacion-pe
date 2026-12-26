package pe.facturacion.common.web;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.function.Function;

/** Página de resultados tal como la recibe el frontend. */
public record PageResponse<T>(List<T> content, long totalElements, int page, int size, int totalPages) {

    static final int MAX_SIZE = 100;

    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(),
                page.getTotalElements(), page.getNumber(), page.getSize(), page.getTotalPages());
    }

    /** Pageable con límites sanos: página no negativa y tamaño entre 1 y 100. */
    public static Pageable pedido(int page, int size, Sort orden) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_SIZE), orden);
    }
}
