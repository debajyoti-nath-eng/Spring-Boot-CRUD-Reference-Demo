package com.example.crudreference.mapper;

import com.example.crudreference.dto.CategoryRequest;
import com.example.crudreference.dto.CategoryResponse;
import com.example.crudreference.dto.CategoryStatsResponse;
import com.example.crudreference.entity.Category;
import com.example.crudreference.repository.CategoryStatsView;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * <b>Mapper layer</b>: converts between {@link Category} entities and DTOs.
 *
 * <p>Written by hand so every step is visible. In larger projects a code generator such as MapStruct
 * produces the same kind of class at compile time. Being a Spring {@link Component}, it is injected into
 * services through their constructors.</p>
 */
@Component
public class CategoryMapper {

    /**
     * @param request validated request
     * @return a new, unsaved entity
     */
    public Category toEntity(CategoryRequest request) {
        return new Category(request.name().trim(), request.description());
    }

    /**
     * Copies every client-editable field (PUT = full replacement).
     *
     * @param target  managed entity to change
     * @param request validated request
     */
    public void update(Category target, CategoryRequest request) {
        target.setName(request.name().trim());
        target.setDescription(request.description());
    }

    /**
     * @param category entity
     * @return response DTO
     */
    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getDescription(),
                category.getVersion(), category.getCreatedAt(), category.getUpdatedAt(),
                category.getCreatedBy(), category.getLastModifiedBy());
    }

    /**
     * @param view native-query projection row
     * @return response DTO, with {@code null} aggregates turned into zero
     */
    public CategoryStatsResponse toStats(CategoryStatsView view) {
        long count = view.getProductCount() == null ? 0L : view.getProductCount();
        BigDecimal value = view.getInventoryValue() == null ? BigDecimal.ZERO : view.getInventoryValue();
        return new CategoryStatsResponse(view.getCategoryId(), view.getCategoryName(), count, value);
    }
}
