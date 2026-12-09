package com.example.crudreference.dto;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * A stable JSON/XML shape for one page of results.
 *
 * <p>Serialising Spring Data's {@link Page} directly is discouraged (its JSON structure is not a stable
 * contract and Spring logs a warning), so controllers convert it to this record.</p>
 *
 * @param content       items on this page
 * @param page          zero-based page number
 * @param size          requested page size
 * @param totalElements total number of matching items
 * @param totalPages    total number of pages
 * @param first         whether this is the first page
 * @param last          whether this is the last page
 * @param sort          sort expression applied, e.g. {@code name: ASC}
 * @param <T>           item type
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages,
                              boolean first, boolean last, String sort) {

    /**
     * Converts a Spring Data page, mapping each element.
     *
     * @param page   source page
     * @param mapper element mapper, e.g. entity to DTO
     * @param <E>    source element type
     * @param <T>    target element type
     * @return the page response
     */
    public static <E, T> PageResponse<T> from(Page<E> page, Function<? super E, ? extends T> mapper) {
        List<T> items = page.getContent().stream().<T>map(mapper).toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(), page.getTotalElements(),
                page.getTotalPages(), page.isFirst(), page.isLast(),
                page.getSort().isSorted() ? page.getSort().toString() : "UNSORTED");
    }
}
