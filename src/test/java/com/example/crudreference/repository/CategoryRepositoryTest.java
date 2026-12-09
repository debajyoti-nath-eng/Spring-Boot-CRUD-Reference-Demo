package com.example.crudreference.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.crudreference.config.JpaConfig;
import com.example.crudreference.entity.Category;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * {@code @DataJpaTest} for {@link CategoryRepository}: derived queries, the native statistics query and the
 * lazy {@code @OneToMany} side of the relationship.
 */
@DataJpaTest
@Import(JpaConfig.class)
class CategoryRepositoryTest {

    @Autowired
    private CategoryRepository categories;
    @Autowired
    private TestEntityManager em;

    @Test
    void derivedQueriesIgnoreCase() {
        assertThat(categories.existsByNameIgnoreCase("BOOKS")).isTrue();
        assertThat(categories.existsByNameIgnoreCase("Garden")).isFalse();
        assertThat(categories.findByNameIgnoreCase("home")).get().extracting(Category::getName).isEqualTo("Home");
    }

    @Test
    void nativeStatsQueryAggregatesPerCategory() {
        categories.saveAndFlush(new Category("Garden", null));

        List<CategoryStatsView> stats = categories.fetchCategoryStats();

        assertThat(stats).extracting(CategoryStatsView::getCategoryName)
                .containsExactly("Books", "Electronics", "Garden", "Home");
        CategoryStatsView electronics = stats.get(1);
        assertThat(electronics.getProductCount()).isEqualTo(3L);
        // 24.99*150 + 39.50*8 + 89.00*0
        assertThat(electronics.getInventoryValue()).isEqualByComparingTo(new BigDecimal("4064.50"));
        CategoryStatsView garden = stats.get(2);
        assertThat(garden.getProductCount()).isZero();
        assertThat(garden.getInventoryValue()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(garden.getCategoryId()).isNotNull();
    }

    @Test
    void oneToManySideLoadsProductsLazily() {
        Long id = categories.findByNameIgnoreCase("Books").orElseThrow().getId();
        em.clear();

        Category books = categories.findById(id).orElseThrow();

        assertThat(books.getProducts()).hasSize(2);
        assertThat(books.getDescription()).isNotBlank();
        assertThat(books.toString()).contains("Books");
        assertThat(books).isEqualTo(categories.findById(id).orElseThrow()).isNotEqualTo(new Category("Books", null));
        assertThat(books.hashCode()).isEqualTo(new Category("x", null).hashCode());
    }
}
