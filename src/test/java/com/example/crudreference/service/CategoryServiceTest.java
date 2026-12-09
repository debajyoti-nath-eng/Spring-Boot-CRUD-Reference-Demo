package com.example.crudreference.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.crudreference.dto.CategoryRequest;
import com.example.crudreference.dto.CategoryResponse;
import com.example.crudreference.dto.CategoryStatsResponse;
import com.example.crudreference.entity.Category;
import com.example.crudreference.exception.ConflictException;
import com.example.crudreference.exception.PreconditionFailedException;
import com.example.crudreference.exception.ResourceNotFoundException;
import com.example.crudreference.mapper.CategoryMapper;
import com.example.crudreference.repository.CategoryRepository;
import com.example.crudreference.repository.CategoryStatsView;
import com.example.crudreference.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

/**
 * Unit test of {@link CategoryService} with Mockito (see {@code ProductServiceTest} for the annotations).
 */
@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private ProductRepository productRepository;
    @Spy
    private CategoryMapper mapper = new CategoryMapper();
    @InjectMocks
    private CategoryService service;

    private static Category category(long id, String name, long version) {
        Category c = new Category(name, "desc");
        c.setId(id);
        c.setVersion(version);
        return c;
    }

    @Test
    void createSavesTrimmedName() {
        when(categoryRepository.existsByNameIgnoreCase("Garden")).thenReturn(false);
        when(categoryRepository.saveAndFlush(any(Category.class))).thenAnswer(inv -> {
            Category c = inv.getArgument(0);
            c.setId(9L);
            return c;
        });

        CategoryResponse response = service.create(new CategoryRequest("  Garden ", null));

        assertThat(response.id()).isEqualTo(9L);
        assertThat(response.name()).isEqualTo("Garden");
    }

    @Test
    void createRejectsDuplicateName() {
        when(categoryRepository.existsByNameIgnoreCase("Books")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CategoryRequest("Books", null)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void getByIdAndList() {
        Category books = category(2L, "Books", 0L);
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(books));
        when(categoryRepository.findAll(PageRequest.of(0, 5))).thenReturn(new PageImpl<>(List.of(books)));

        assertThat(service.getById(2L).name()).isEqualTo("Books");
        assertThat(service.list(PageRequest.of(0, 5)).getContent()).hasSize(1);
    }

    @Test
    void getByIdThrowsWhenMissing() {
        when(categoryRepository.findById(2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(2L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateRenamesWhenNameFree() {
        Category books = category(2L, "Books", 1L);
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(books));
        when(categoryRepository.existsByNameIgnoreCase("Novels")).thenReturn(false);
        when(categoryRepository.saveAndFlush(books)).thenReturn(books);

        CategoryResponse response = service.update(2L, new CategoryRequest("Novels", "Fiction"), 1L);

        assertThat(response.name()).isEqualTo("Novels");
        assertThat(response.description()).isEqualTo("Fiction");
    }

    @Test
    void updateKeepingSameNameSkipsDuplicateCheck() {
        Category books = category(2L, "Books", 1L);
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(books));
        when(categoryRepository.saveAndFlush(books)).thenReturn(books);

        service.update(2L, new CategoryRequest("BOOKS", null), null);

        verify(categoryRepository, never()).existsByNameIgnoreCase(any());
    }

    @Test
    void updateRejectsTakenNameAndStaleVersion() {
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(category(2L, "Books", 1L)));
        when(categoryRepository.existsByNameIgnoreCase("Home")).thenReturn(true);

        assertThatThrownBy(() -> service.update(2L, new CategoryRequest("Home", null), null))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.update(2L, new CategoryRequest("Home", null), 0L))
                .isInstanceOf(PreconditionFailedException.class);
    }

    @Test
    void deleteEmptyCategory() {
        Category home = category(3L, "Home", 0L);
        when(categoryRepository.findById(3L)).thenReturn(Optional.of(home));
        when(productRepository.countByCategoryId(3L)).thenReturn(0L);

        service.delete(3L, 0L);

        verify(categoryRepository).delete(home);
    }

    @Test
    void deleteRefusesCategoryWithProducts() {
        when(categoryRepository.findById(3L)).thenReturn(Optional.of(category(3L, "Home", 0L)));
        when(productRepository.countByCategoryId(3L)).thenReturn(2L);

        assertThatThrownBy(() -> service.delete(3L, null))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("2 product");
        verify(categoryRepository, never()).delete(any());
    }

    @Test
    void statsMapsNullAggregatesToZero() {
        CategoryStatsView empty = new CategoryStatsView() {
            public Long getCategoryId() { return 3L; }
            public String getCategoryName() { return "Home"; }
            public Long getProductCount() { return null; }
            public BigDecimal getInventoryValue() { return null; }
        };
        when(categoryRepository.fetchCategoryStats()).thenReturn(List.of(empty));

        assertThat(service.stats()).containsExactly(new CategoryStatsResponse(3L, "Home", 0L, BigDecimal.ZERO));
    }

    @Test
    void checkVersionTreatsNullActualAsMismatch() {
        assertThatThrownBy(() -> CategoryService.checkVersion(null, 1L))
                .isInstanceOf(PreconditionFailedException.class);
    }
}
