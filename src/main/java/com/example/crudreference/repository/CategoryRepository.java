package com.example.crudreference.repository;

import com.example.crudreference.entity.Category;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * Data access for {@link Category}.
 *
 * <p><b>Spring Data JPA feature: {@link JpaRepository}.</b> Extending it gives CRUD, paging and sorting
 * ({@code save}, {@code findById}, {@code findAll(Pageable)}, {@code deleteById} ...) without writing any
 * implementation: Spring creates a proxy at start-up.</p>
 */
public interface CategoryRepository extends JpaRepository<Category, Long> {

    /**
     * <b>Derived query.</b> Spring parses the method name and generates
     * {@code select c from Category c where upper(c.name) = upper(?1)}.
     *
     * @param name category name, any case
     * @return the category, if present
     */
    Optional<Category> findByNameIgnoreCase(String name);

    /**
     * <b>Derived exists-query</b>, used to reject duplicate names before inserting.
     *
     * @param name category name, any case
     * @return {@code true} if a category with that name exists
     */
    boolean existsByNameIgnoreCase(String name);

    /**
     * <b>Native SQL {@code @Query} with an interface projection.</b>
     * Aggregates per category in the database (one query, no entities loaded). Column aliases must match the
     * getter names of {@link CategoryStatsView}. Values are bound as parameters by Spring; nothing is
     * concatenated into the SQL string, so this is safe from SQL injection.
     *
     * @return one row per category with its product count and total inventory value
     */
    @Query(nativeQuery = true, value = """
            SELECT c.id                                  AS categoryId,
                   c.name                                AS categoryName,
                   COUNT(p.id)                           AS productCount,
                   COALESCE(SUM(p.price * p.stock), 0)   AS inventoryValue
            FROM category c
            LEFT JOIN product p ON p.category_id = c.id
            GROUP BY c.id, c.name
            ORDER BY c.name
            """)
    List<CategoryStatsView> fetchCategoryStats();
}
