package com.example.crudreference.repository;

import static com.example.crudreference.repository.ProductSpecifications.hasStatus;
import static com.example.crudreference.repository.ProductSpecifications.inCategory;
import static com.example.crudreference.repository.ProductSpecifications.nameContains;
import static com.example.crudreference.repository.ProductSpecifications.priceBetween;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.crudreference.config.JpaConfig;
import com.example.crudreference.entity.Category;
import com.example.crudreference.entity.Product;
import com.example.crudreference.entity.ProductStatus;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

/**
 * <b>Repository slice test</b> with {@code @DataJpaTest}.
 *
 * <p>Starts only JPA: entities, repositories, Flyway (so the real migrations and seed data are applied) and
 * an embedded H2 database. Each test runs in a transaction that is rolled back afterwards, so tests do not
 * affect each other. {@code @Import(JpaConfig.class)} adds auditing, which is not part of the slice by
 * default. {@link TestEntityManager} is used to prepare data and to flush/clear the persistence context so
 * that queries really hit the database.</p>
 */
@DataJpaTest
@Import(JpaConfig.class)
class ProductRepositoryTest {

    @Autowired
    private ProductRepository products;
    @Autowired
    private CategoryRepository categories;
    @Autowired
    private TestEntityManager em;

    private Category electronics;

    @BeforeEach
    void setUp() {
        electronics = categories.findByNameIgnoreCase("electronics").orElseThrow();
    }

    private Product newProduct(String sku, String name, String price, int stock) {
        Product p = new Product();
        p.setSku(sku);
        p.setName(name);
        p.setPrice(new BigDecimal(price));
        p.setStock(stock);
        p.setStatus(ProductStatus.ACTIVE);
        p.setCategory(electronics);
        return p;
    }

    @Test
    void flywaySeedDataIsLoaded() {
        assertThat(categories.count()).isEqualTo(3);
        assertThat(products.count()).isEqualTo(6);
    }

    @Test
    void auditingAndVersionAreFilledOnInsertAndUpdate() {
        Product saved = products.saveAndFlush(newProduct("ELE-5000", "Webcam", "59.00", 10));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getVersion()).isZero();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getCreatedBy()).isEqualTo(JpaConfig.SYSTEM_AUDITOR);
        assertThat(saved.getLastModifiedBy()).isEqualTo(JpaConfig.SYSTEM_AUDITOR);

        saved.setStock(11);
        Product updated = products.saveAndFlush(saved);
        assertThat(updated.getVersion()).isEqualTo(1L);
        assertThat(updated.getUpdatedAt()).isAfterOrEqualTo(updated.getCreatedAt());
    }

    @Test
    void staleVersionCausesOptimisticLockingFailure() {
        Long id = products.saveAndFlush(newProduct("ELE-5001", "Tablet", "199.00", 3)).getId();
        em.clear();

        Product stale = products.findById(id).orElseThrow();
        em.detach(stale);                                   // simulates another user's copy
        Product current = products.findById(id).orElseThrow();
        current.setPrice(new BigDecimal("189.00"));
        products.saveAndFlush(current);                     // version 0 -> 1

        stale.setPrice(new BigDecimal("179.00"));           // still version 0
        assertThatThrownBy(() -> products.saveAndFlush(stale))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    void uniqueSkuIsEnforcedByTheDatabase() {
        assertThatThrownBy(() -> products.saveAndFlush(newProduct("ELE-1001", "Duplicate", "1.00", 1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void derivedQueries() {
        assertThat(products.findBySku("ELE-1001")).get()
                .satisfies(p -> assertThat(p.getCategory().getName()).isEqualTo("Electronics"));
        assertThat(products.existsBySku("BOO-2001")).isTrue();
        assertThat(products.existsBySku("XXX-0000")).isFalse();
        Long mouseId = products.findBySku("ELE-1001").orElseThrow().getId();
        assertThat(products.existsBySkuAndIdNot("ELE-1001", mouseId)).isFalse();
        assertThat(products.existsBySkuAndIdNot("ELE-1002", mouseId)).isTrue();
        assertThat(products.countByCategoryId(electronics.getId())).isEqualTo(3);
    }

    @Test
    void projectionReturnsOnlySelectedColumns() {
        Page<ProductSummaryView> page = products.findByStatus(ProductStatus.ACTIVE, PageRequest.of(0, 10, Sort.by("price")));

        assertThat(page.getTotalElements()).isEqualTo(4);
        assertThat(page.getContent()).extracting(ProductSummaryView::getSku)
                .containsExactly("ELE-1001", "BOO-2001", "ELE-1002", "BOO-2002");
    }

    @Test
    void jpqlLowStockQueryWithPaging() {
        Page<Product> page = products.findLowStock(10, ProductStatus.ACTIVE, PageRequest.of(0, 1, Sort.by("stock")));

        assertThat(page.getTotalElements()).isEqualTo(2);          // ELE-1002 (8) and BOO-2002 (5); ELE-1003 is INACTIVE
        assertThat(page.getContent()).extracting(Product::getSku).containsExactly("BOO-2002");
    }

    @Test
    void specificationsCombineAndIgnoreNulls() {
        Specification<Product> spec = Specification.allOf(
                nameContains("  KEY "), inCategory(electronics.getId()), hasStatus(null), priceBetween(null, null));
        assertThat(products.findAll(spec, PageRequest.of(0, 10)).getContent())
                .extracting(Product::getSku).containsExactly("ELE-1003");

        List<Product> midRange = products.findAll(priceBetween(new BigDecimal("20"), new BigDecimal("40")));
        assertThat(midRange).extracting(Product::getSku).containsExactlyInAnyOrder("ELE-1001", "ELE-1002", "BOO-2001");
        assertThat(products.findAll(priceBetween(new BigDecimal("45"), null))).hasSize(2);
        assertThat(products.findAll(priceBetween(null, new BigDecimal("20")))).hasSize(1);
        assertThat(products.findAll(hasStatus(ProductStatus.DISCONTINUED))).hasSize(1);
        assertThat(products.findAll(nameContains(""))).hasSize(6);
    }

    @Test
    void likeWildcardsInUserInputAreEscaped() {
        products.saveAndFlush(newProduct("ELE-5002", "100% Cotton Cable", "5.00", 1));

        assertThat(products.findAll(nameContains("100%"))).extracting(Product::getSku).containsExactly("ELE-5002");
        assertThat(products.findAll(nameContains("%"))).hasSize(1);
        assertThat(products.findAll(nameContains("_"))).isEmpty();
        assertThat(ProductSpecifications.escapeLike("a\\b")).isEqualTo("a\\\\b");
    }

    @Test
    void entityEqualityIsIdBased() {
        Product a = products.findBySku("ELE-1001").orElseThrow();
        Product b = products.findById(a.getId()).orElseThrow();
        Product unsaved = newProduct("ELE-5003", "x", "1", 1);

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b).isNotEqualTo(unsaved).isNotEqualTo("ELE-1001");
        assertThat(unsaved).isEqualTo(unsaved).isNotEqualTo(newProduct("ELE-5003", "x", "1", 1));
        assertThat(a.toString()).contains("ELE-1001");
    }
}
