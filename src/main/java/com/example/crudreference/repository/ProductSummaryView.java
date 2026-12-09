package com.example.crudreference.repository;

import java.math.BigDecimal;

/**
 * <b>Spring Data JPA feature: closed interface projection</b> used with derived queries.
 *
 * <p>When a repository method returns this type, Spring Data selects only these four columns instead of
 * the whole entity, which makes "lightweight list" endpoints cheaper.</p>
 */
public interface ProductSummaryView {

    /** @return product id */
    Long getId();

    /** @return stock-keeping unit */
    String getSku();

    /** @return display name */
    String getName();

    /** @return unit price */
    BigDecimal getPrice();
}
