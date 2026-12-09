package com.example.crudreference.repository;

import com.example.crudreference.entity.Product;
import com.example.crudreference.entity.ProductStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Data access for {@link Product}; a tour of Spring Data JPA query styles.
 *
 * <ul>
 *   <li><b>{@link JpaRepository}</b>: CRUD, paging and sorting for free.</li>
 *   <li><b>{@link JpaSpecificationExecutor}</b>: dynamic, type-safe filtering with
 *       {@link Specification} (see {@link ProductSpecifications}).</li>
 *   <li><b>Derived queries</b>: queries generated from method names.</li>
 *   <li><b>{@code @Query} JPQL</b>: hand-written object queries with named parameters.</li>
 *   <li><b>Projections</b>: return {@link ProductSummaryView} instead of the full entity.</li>
 *   <li><b>{@code @EntityGraph}</b>: fetch the lazy {@code category} in the same query.</li>
 * </ul>
 */
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    /**
     * <b>{@code @EntityGraph} on an inherited method.</b> Re-declaring {@code findAll(Specification, Pageable)}
     * lets us add an entity graph so each product's category is joined in the same SELECT, avoiding N+1 queries
     * when the list is mapped to DTOs.
     *
     * @param spec     filter built from request parameters, may be {@code null} for "no filter"
     * @param pageable page number, size and sort
     * @return one page of products with their categories initialised
     */
    @Override
    @EntityGraph(attributePaths = "category")
    Page<Product> findAll(Specification<Product> spec, Pageable pageable);

    /**
     * <b>Derived query</b> with an entity graph: {@code where p.sku = ?1}.
     *
     * @param sku stock-keeping unit
     * @return the product, if present
     */
    @EntityGraph(attributePaths = "category")
    Optional<Product> findBySku(String sku);

    /**
     * <b>Derived exists-query</b>, used to reject duplicate SKUs.
     *
     * @param sku stock-keeping unit
     * @return {@code true} if a product with that SKU exists
     */
    boolean existsBySku(String sku);

    /**
     * <b>Derived exists-query</b> that excludes one id, used when updating a product's SKU.
     *
     * @param sku stock-keeping unit
     * @param id  id of the product being updated
     * @return {@code true} if <em>another</em> product already uses the SKU
     */
    boolean existsBySkuAndIdNot(String sku, Long id);

    /**
     * <b>Derived count query</b> navigating the relationship: {@code where p.category.id = ?1}.
     *
     * @param categoryId category id
     * @return number of products in the category
     */
    long countByCategoryId(Long categoryId);

    /**
     * <b>Derived query returning a projection, with paging.</b> Only {@code id, sku, name, price} are selected.
     *
     * @param status   status filter
     * @param pageable page and sort
     * @return one page of summaries
     */
    Page<ProductSummaryView> findByStatus(ProductStatus status, Pageable pageable);

    /**
     * <b>JPQL {@code @Query} with named parameters and paging.</b>
     * {@code :threshold} is a bind parameter, never string concatenation, so user input cannot change the query.
     * A separate {@code countQuery} is given so Spring does not have to derive one for the page total.
     *
     * @param threshold products with {@code stock <= threshold} are returned
     * @param status    only products in this status
     * @param pageable  page and sort
     * @return one page of low-stock products
     */
    @Query(value = """
            select p from Product p join fetch p.category
            where p.stock <= :threshold and p.status = :status
            """,
            countQuery = "select count(p) from Product p where p.stock <= :threshold and p.status = :status")
    Page<Product> findLowStock(@Param("threshold") int threshold,
                               @Param("status") ProductStatus status,
                               Pageable pageable);
}
