package com.example.crudreference.dto;

import com.example.crudreference.entity.ProductStatus;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * <b>Response DTO</b> for a product. The related category is flattened to {@code categoryId} and
 * {@code categoryName}, so the JSON never contains JPA proxies or bidirectional cycles.
 *
 * @param id           database id
 * @param sku          stock-keeping unit
 * @param name         display name
 * @param description  optional description
 * @param price        unit price
 * @param stock        units in stock
 * @param status       lifecycle status
 * @param categoryId   owning category id
 * @param categoryName owning category name
 * @param version      optimistic-locking version (also the {@code ETag})
 * @param createdAt    creation time (auditing)
 * @param updatedAt    last update time (auditing)
 */
public record ProductResponse(
        Long id,
        String sku,
        String name,
        String description,
        BigDecimal price,
        Integer stock,
        ProductStatus status,
        Long categoryId,
        String categoryName,
        Long version,
        Instant createdAt,
        Instant updatedAt) {
}
