package com.example.crudreference.repository;

import java.math.BigDecimal;

/**
 * <b>Spring Data JPA feature: interface-based projection</b> for a native query.
 *
 * <p>Spring creates a proxy that maps each column alias of
 * {@link CategoryRepository#fetchCategoryStats()} to the getter of the same name, converting numeric types
 * (e.g. {@code BIGINT} to {@code Long}) as needed.</p>
 */
public interface CategoryStatsView {

    /** @return category id */
    Long getCategoryId();

    /** @return category name */
    String getCategoryName();

    /** @return number of products in the category */
    Long getProductCount();

    /** @return sum of {@code price * stock} over the category's products */
    BigDecimal getInventoryValue();
}
