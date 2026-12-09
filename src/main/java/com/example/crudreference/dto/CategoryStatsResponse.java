package com.example.crudreference.dto;

import java.math.BigDecimal;

/**
 * <b>Response DTO</b> for the per-category statistics produced by a native SQL query.
 *
 * @param categoryId     category id
 * @param categoryName   category name
 * @param productCount   number of products in the category
 * @param inventoryValue sum of {@code price * stock}
 */
public record CategoryStatsResponse(Long categoryId, String categoryName, long productCount, BigDecimal inventoryValue) {
}
