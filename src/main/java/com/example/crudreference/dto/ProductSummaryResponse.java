package com.example.crudreference.dto;

import java.math.BigDecimal;

/**
 * <b>Response DTO</b> built from the {@code ProductSummaryView} projection: a lightweight list item.
 *
 * @param id    product id
 * @param sku   stock-keeping unit
 * @param name  display name
 * @param price unit price
 */
public record ProductSummaryResponse(Long id, String sku, String name, BigDecimal price) {
}
