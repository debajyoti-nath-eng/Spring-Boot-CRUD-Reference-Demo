package com.example.crudreference.dto;

import com.example.crudreference.entity.ProductStatus;
import java.math.BigDecimal;

/**
 * Optional filters for the product list endpoint. Each {@code null} field means "do not filter on this".
 * The service turns the non-null ones into JPA {@code Specification}s.
 *
 * @param name       case-insensitive "name contains"
 * @param categoryId owning category
 * @param status     lifecycle status
 * @param minPrice   inclusive lower price bound
 * @param maxPrice   inclusive upper price bound
 */
public record ProductSearchCriteria(String name, Long categoryId, ProductStatus status,
                                    BigDecimal minPrice, BigDecimal maxPrice) {
}
