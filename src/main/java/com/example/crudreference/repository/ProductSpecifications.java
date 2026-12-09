package com.example.crudreference.repository;

import com.example.crudreference.entity.Product;
import com.example.crudreference.entity.ProductStatus;
import java.math.BigDecimal;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * <b>Spring Data JPA feature: {@link Specification}</b> (the JPA Criteria API, wrapped).
 *
 * <p>Each method returns one reusable predicate; the service combines only the ones the client asked for
 * with {@code Specification.allOf(...)}. A method returns {@code null} when its filter value is absent,
 * and Spring Data ignores {@code null} specifications, so optional filters need no {@code if} chains in
 * the caller.</p>
 *
 * <p>Every value is passed to the Criteria API as a bind parameter, so there is no SQL injection risk.
 * {@code LIKE} wildcards in user input are escaped so "100%" searches for a literal percent sign.</p>
 */
public final class ProductSpecifications {

    private static final char LIKE_ESCAPE = '\\';

    private ProductSpecifications() {
        // static factory methods only
    }

    /**
     * Case-insensitive "name contains" filter.
     *
     * @param text text to look for; blank means "no filter"
     * @return the predicate, or {@code null} when {@code text} is blank
     */
    public static Specification<Product> nameContains(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String pattern = "%" + escapeLike(text.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get("name")), pattern, LIKE_ESCAPE);
    }

    /**
     * Filter by owning category (navigates the {@code @ManyToOne}).
     *
     * @param categoryId category id; {@code null} means "no filter"
     * @return the predicate, or {@code null}
     */
    public static Specification<Product> inCategory(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("category").get("id"), categoryId);
    }

    /**
     * Filter by status.
     *
     * @param status status; {@code null} means "no filter"
     * @return the predicate, or {@code null}
     */
    public static Specification<Product> hasStatus(ProductStatus status) {
        if (status == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    /**
     * Inclusive price range; either bound may be open.
     *
     * @param min lower bound or {@code null}
     * @param max upper bound or {@code null}
     * @return the predicate, or {@code null} when both bounds are {@code null}
     */
    public static Specification<Product> priceBetween(BigDecimal min, BigDecimal max) {
        if (min == null && max == null) {
            return null;
        }
        if (min == null) {
            return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("price"), max);
        }
        if (max == null) {
            return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("price"), min);
        }
        return (root, query, cb) -> cb.between(root.get("price"), min, max);
    }

    /**
     * Escapes the LIKE wildcards {@code %} and {@code _} (and the escape character itself).
     *
     * @param value raw user input
     * @return input safe to embed in a LIKE pattern
     */
    static String escapeLike(String value) {
        StringBuilder sb = new StringBuilder(value.length());
        for (char c : value.toCharArray()) {
            if (c == '%' || c == '_' || c == LIKE_ESCAPE) {
                sb.append(LIKE_ESCAPE);
            }
            sb.append(c);
        }
        return sb.toString();
    }
}
