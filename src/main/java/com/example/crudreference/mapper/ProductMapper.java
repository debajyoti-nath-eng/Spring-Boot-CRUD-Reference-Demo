package com.example.crudreference.mapper;

import com.example.crudreference.dto.ProductRequest;
import com.example.crudreference.dto.ProductResponse;
import com.example.crudreference.dto.ProductSummaryResponse;
import com.example.crudreference.entity.Category;
import com.example.crudreference.entity.Product;
import com.example.crudreference.entity.ProductStatus;
import com.example.crudreference.repository.ProductSummaryView;
import org.springframework.stereotype.Component;

/**
 * <b>Mapper layer</b>: converts between {@link Product} entities and DTOs, and implements the difference
 * between a full update (PUT) and a partial update (PATCH).
 */
@Component
public class ProductMapper {

    /**
     * Builds a new entity for POST. Status defaults to {@link ProductStatus#ACTIVE} when not sent.
     *
     * @param request  validated request
     * @param category the (already loaded) category referenced by {@code request.categoryId()}
     * @return a new, unsaved entity
     */
    public Product toEntity(ProductRequest request, Category category) {
        Product product = new Product();
        product.setSku(request.sku());
        product.setName(request.name().trim());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setStock(request.stock());
        product.setStatus(request.status() == null ? ProductStatus.ACTIVE : request.status());
        product.setCategory(category);
        return product;
    }

    /**
     * <b>PUT semantics</b>: every editable field is replaced, including clearing the description when it is
     * omitted.
     *
     * @param target   managed entity
     * @param request  request validated with the {@code OnUpdate} group
     * @param category referenced category
     */
    public void replace(Product target, ProductRequest request, Category category) {
        target.setSku(request.sku());
        target.setName(request.name().trim());
        target.setDescription(request.description());
        target.setPrice(request.price());
        target.setStock(request.stock());
        target.setStatus(request.status());
        target.setCategory(category);
    }

    /**
     * <b>PATCH semantics</b> (JSON Merge Patch style): only non-null fields are copied.
     *
     * @param target   managed entity
     * @param request  request validated with the {@code OnPatch} group
     * @param category new category, or {@code null} to keep the current one
     */
    public void patch(Product target, ProductRequest request, Category category) {
        if (request.sku() != null) {
            target.setSku(request.sku());
        }
        if (request.name() != null) {
            target.setName(request.name().trim());
        }
        if (request.description() != null) {
            target.setDescription(request.description());
        }
        if (request.price() != null) {
            target.setPrice(request.price());
        }
        if (request.stock() != null) {
            target.setStock(request.stock());
        }
        if (request.status() != null) {
            target.setStatus(request.status());
        }
        if (category != null) {
            target.setCategory(category);
        }
    }

    /**
     * @param product entity whose category is initialised (inside a transaction or fetched with it)
     * @return response DTO
     */
    public ProductResponse toResponse(Product product) {
        Category category = product.getCategory();
        return new ProductResponse(product.getId(), product.getSku(), product.getName(), product.getDescription(),
                product.getPrice(), product.getStock(), product.getStatus(),
                category == null ? null : category.getId(),
                category == null ? null : category.getName(),
                product.getVersion(), product.getCreatedAt(), product.getUpdatedAt());
    }

    /**
     * @param view projection row
     * @return summary DTO
     */
    public ProductSummaryResponse toSummary(ProductSummaryView view) {
        return new ProductSummaryResponse(view.getId(), view.getSku(), view.getName(), view.getPrice());
    }
}
