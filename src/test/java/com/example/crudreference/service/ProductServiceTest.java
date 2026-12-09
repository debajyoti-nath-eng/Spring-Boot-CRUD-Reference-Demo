package com.example.crudreference.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.crudreference.dto.ProductRequest;
import com.example.crudreference.dto.ProductResponse;
import com.example.crudreference.dto.ProductSearchCriteria;
import com.example.crudreference.dto.ProductSummaryResponse;
import com.example.crudreference.entity.Category;
import com.example.crudreference.entity.Product;
import com.example.crudreference.entity.ProductStatus;
import com.example.crudreference.exception.ConflictException;
import com.example.crudreference.exception.InvalidReferenceException;
import com.example.crudreference.exception.PreconditionFailedException;
import com.example.crudreference.exception.ResourceNotFoundException;
import com.example.crudreference.mapper.ProductMapper;
import com.example.crudreference.repository.CategoryRepository;
import com.example.crudreference.repository.ProductRepository;
import com.example.crudreference.repository.ProductSummaryView;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

/**
 * <b>Pure unit test</b> of {@link ProductService} with <b>JUnit 5 + Mockito</b>: no Spring context, no
 * database, so it runs in milliseconds.
 *
 * <ul>
 *   <li>{@code @ExtendWith(MockitoExtension.class)} initialises the annotated fields.</li>
 *   <li>{@code @Mock} creates fake repositories whose behaviour is scripted with {@code when(...)}.</li>
 *   <li>{@code @Spy} uses the real {@link ProductMapper} (it has no dependencies).</li>
 *   <li>{@code @InjectMocks} builds the service through its constructor with those objects.</li>
 *   <li>{@code verify(...)} and {@link ArgumentCaptor} check how the repositories were called.</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Spy
    private ProductMapper mapper = new ProductMapper();
    @InjectMocks
    private ProductService service;

    private Category electronics;

    @BeforeEach
    void setUp() {
        electronics = new Category("Electronics", "Gadgets");
        electronics.setId(1L);
    }

    private Product product(long id, String sku, long version) {
        Product p = new Product();
        p.setId(id);
        p.setSku(sku);
        p.setName("Mouse");
        p.setDescription("desc");
        p.setPrice(new BigDecimal("10.00"));
        p.setStock(5);
        p.setStatus(ProductStatus.ACTIVE);
        p.setCategory(electronics);
        p.setVersion(version);
        return p;
    }

    private static ProductRequest request(String sku, ProductStatus status, Long categoryId) {
        return new ProductRequest(sku, " Mouse ", "desc", new BigDecimal("10.00"), 5, status, categoryId);
    }

    @Nested
    @DisplayName("create")
    class Create {

        @Test
        void savesProductWithDefaultStatusAndReturnsDto() {
            when(productRepository.existsBySku("ELE-1234")).thenReturn(false);
            when(categoryRepository.findById(1L)).thenReturn(Optional.of(electronics));
            when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(inv -> {
                Product p = inv.getArgument(0);
                p.setId(42L);
                p.setVersion(0L);
                return p;
            });

            ProductResponse response = service.create(request("ELE-1234", null, 1L));

            ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
            verify(productRepository).saveAndFlush(saved.capture());
            assertThat(saved.getValue().getStatus()).isEqualTo(ProductStatus.ACTIVE);
            assertThat(saved.getValue().getName()).isEqualTo("Mouse");   // trimmed
            assertThat(response.id()).isEqualTo(42L);
            assertThat(response.categoryName()).isEqualTo("Electronics");
        }

        @Test
        void rejectsDuplicateSku() {
            when(productRepository.existsBySku("ELE-1234")).thenReturn(true);

            assertThatThrownBy(() -> service.create(request("ELE-1234", null, 1L)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("ELE-1234");
            verify(productRepository, never()).saveAndFlush(any());
        }

        @Test
        void rejectsUnknownCategory() {
            when(categoryRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.create(request("ELE-1234", null, 99L)))
                    .isInstanceOf(InvalidReferenceException.class)
                    .hasMessageContaining("categoryId");
        }
    }

    @Nested
    @DisplayName("read")
    class Read {

        @Test
        void getByIdReturnsDto() {
            when(productRepository.findById(7L)).thenReturn(Optional.of(product(7L, "ELE-1001", 2L)));

            ProductResponse response = service.getById(7L);

            assertThat(response.sku()).isEqualTo("ELE-1001");
            assertThat(response.version()).isEqualTo(2L);
        }

        @Test
        void getByIdThrowsWhenMissing() {
            when(productRepository.findById(7L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getById(7L)).isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        void getBySkuFindsOrThrows() {
            when(productRepository.findBySku("ELE-1001")).thenReturn(Optional.of(product(1L, "ELE-1001", 0L)));
            when(productRepository.findBySku("ELE-9999")).thenReturn(Optional.empty());

            assertThat(service.getBySku("ELE-1001").id()).isEqualTo(1L);
            assertThatThrownBy(() -> service.getBySku("ELE-9999")).isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        @SuppressWarnings("unchecked")
        void searchCombinesSpecificationsAndMapsPage() {
            Pageable pageable = PageRequest.of(0, 10);
            when(productRepository.findAll(any(Specification.class), eq(pageable)))
                    .thenReturn(new PageImpl<>(List.of(product(1L, "ELE-1001", 0L)), pageable, 1));

            Page<ProductResponse> page = service.search(new ProductSearchCriteria("mou", 1L, ProductStatus.ACTIVE,
                    BigDecimal.ONE, BigDecimal.TEN), pageable);

            assertThat(page.getTotalElements()).isEqualTo(1);
            assertThat(page.getContent().get(0).sku()).isEqualTo("ELE-1001");
        }

        @Test
        void summariesMapProjection() {
            ProductSummaryView view = new ProductSummaryView() {
                public Long getId() { return 3L; }
                public String getSku() { return "BOO-2001"; }
                public String getName() { return "Clean Code"; }
                public BigDecimal getPrice() { return new BigDecimal("32.00"); }
            };
            Pageable pageable = PageRequest.of(0, 5);
            when(productRepository.findByStatus(ProductStatus.ACTIVE, pageable))
                    .thenReturn(new PageImpl<>(List.of(view), pageable, 1));

            Page<ProductSummaryResponse> page = service.summaries(ProductStatus.ACTIVE, pageable);

            assertThat(page.getContent()).containsExactly(
                    new ProductSummaryResponse(3L, "BOO-2001", "Clean Code", new BigDecimal("32.00")));
        }

        @Test
        void lowStockQueriesActiveProducts() {
            Pageable pageable = PageRequest.of(0, 5);
            when(productRepository.findLowStock(anyInt(), eq(ProductStatus.ACTIVE), eq(pageable)))
                    .thenReturn(new PageImpl<>(List.of(product(1L, "ELE-1002", 0L)), pageable, 1));

            assertThat(service.lowStock(10, pageable).getContent()).hasSize(1);
            verify(productRepository).findLowStock(10, ProductStatus.ACTIVE, pageable);
        }
    }

    @Nested
    @DisplayName("update")
    class Update {

        @Test
        void replaceOverwritesAllFields() {
            Product existing = product(5L, "ELE-1001", 1L);
            when(productRepository.findById(5L)).thenReturn(Optional.of(existing));
            when(productRepository.existsBySkuAndIdNot("ELE-2002", 5L)).thenReturn(false);
            when(categoryRepository.findById(1L)).thenReturn(Optional.of(electronics));
            when(productRepository.saveAndFlush(existing)).thenReturn(existing);

            ProductRequest put = new ProductRequest("ELE-2002", "Keyboard", null, new BigDecimal("20.00"), 3,
                    ProductStatus.INACTIVE, 1L);
            ProductResponse response = service.replace(5L, put, 1L);

            assertThat(response.sku()).isEqualTo("ELE-2002");
            assertThat(response.description()).isNull();   // PUT clears omitted fields
            assertThat(response.status()).isEqualTo(ProductStatus.INACTIVE);
        }

        @Test
        void replaceFailsOnStaleIfMatch() {
            when(productRepository.findById(5L)).thenReturn(Optional.of(product(5L, "ELE-1001", 3L)));

            assertThatThrownBy(() -> service.replace(5L, request("ELE-1001", ProductStatus.ACTIVE, 1L), 2L))
                    .isInstanceOf(PreconditionFailedException.class)
                    .hasMessageContaining("2").hasMessageContaining("3");
        }

        @Test
        void replaceRejectsSkuOfAnotherProduct() {
            when(productRepository.findById(5L)).thenReturn(Optional.of(product(5L, "ELE-1001", 0L)));
            when(productRepository.existsBySkuAndIdNot("ELE-1002", 5L)).thenReturn(true);

            assertThatThrownBy(() -> service.replace(5L, request("ELE-1002", ProductStatus.ACTIVE, 1L), null))
                    .isInstanceOf(ConflictException.class);
        }

        @Test
        void patchChangesOnlyProvidedFields() {
            Product existing = product(5L, "ELE-1001", 0L);
            when(productRepository.findById(5L)).thenReturn(Optional.of(existing));
            when(productRepository.saveAndFlush(existing)).thenReturn(existing);

            ProductRequest patch = new ProductRequest(null, null, null, new BigDecimal("12.50"), null, null, null);
            ProductResponse response = service.patch(5L, patch, 0L);

            assertThat(response.price()).isEqualByComparingTo("12.50");
            assertThat(response.name()).isEqualTo("Mouse");
            assertThat(response.description()).isEqualTo("desc");
            verify(categoryRepository, never()).findById(any());
        }

        @Test
        void patchCanMoveCategoryAndChangeSku() {
            Category books = new Category("Books", null);
            books.setId(2L);
            Product existing = product(5L, "ELE-1001", 0L);
            when(productRepository.findById(5L)).thenReturn(Optional.of(existing));
            when(productRepository.existsBySkuAndIdNot("BOO-1001", 5L)).thenReturn(false);
            when(categoryRepository.findById(2L)).thenReturn(Optional.of(books));
            when(productRepository.saveAndFlush(existing)).thenReturn(existing);

            ProductRequest patch = new ProductRequest("BOO-1001", "Book", "d", null, 9, ProductStatus.DISCONTINUED, 2L);
            ProductResponse response = service.patch(5L, patch, null);

            assertThat(response.categoryName()).isEqualTo("Books");
            assertThat(response.sku()).isEqualTo("BOO-1001");
            assertThat(response.stock()).isEqualTo(9);
            assertThat(response.status()).isEqualTo(ProductStatus.DISCONTINUED);
        }
    }

    @Nested
    @DisplayName("delete")
    class Delete {

        @Test
        void deletesWhenVersionMatches() {
            Product existing = product(5L, "ELE-1001", 4L);
            when(productRepository.findById(5L)).thenReturn(Optional.of(existing));

            service.delete(5L, 4L);

            verify(productRepository).delete(existing);
        }

        @Test
        void throwsWhenMissing() {
            when(productRepository.findById(5L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.delete(5L, null)).isInstanceOf(ResourceNotFoundException.class);
        }
    }
}
