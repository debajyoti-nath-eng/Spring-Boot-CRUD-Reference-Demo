package com.example.crudreference.controller;

import com.example.crudreference.dto.CategoryRequest;
import com.example.crudreference.dto.CategoryResponse;
import com.example.crudreference.dto.CategoryStatsResponse;
import com.example.crudreference.dto.PageResponse;
import com.example.crudreference.dto.ProductResponse;
import com.example.crudreference.dto.ProductSearchCriteria;
import com.example.crudreference.service.CategoryService;
import com.example.crudreference.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST endpoints for categories, plus the nested sub-resource {@code /categories/{id}/products}.
 *
 * <p>Uses plain <b>{@code @Valid}</b> on the request body (the {@code Default} validation group), in contrast
 * to {@link ProductController}, which selects groups with {@code @Validated(...)}. See
 * {@link ProductController} for a description of the other Spring MVC annotations.</p>
 */
@RestController
@RequestMapping(path = "/api/v1/categories", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@Tag(name = "Categories", description = "CRUD for categories, their products and statistics")
public class CategoryController {

    private final CategoryService categoryService;
    private final ProductService productService;

    /**
     * @param categoryService category business logic
     * @param productService  product business logic (for the nested products list)
     */
    public CategoryController(CategoryService categoryService, ProductService productService) {
        this.categoryService = categoryService;
        this.productService = productService;
    }

    /**
     * @param request validated body
     * @return <b>201 Created</b> with {@code Location} and {@code ETag}
     */
    @Operation(summary = "Create a category")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
        CategoryResponse created = categoryService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).eTag(ETags.of(created.version())).body(created);
    }

    /**
     * @param id          category id
     * @param ifNoneMatch optional ETag the client already has
     * @return <b>200 OK</b> with {@code ETag}, or <b>304 Not Modified</b>
     */
    @Operation(summary = "Get a category by id")
    @GetMapping("/{id}")
    public ResponseEntity<CategoryResponse> getById(
            @PathVariable @Positive Long id,
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
        CategoryResponse category = categoryService.getById(id);
        String etag = ETags.of(category.version());
        if (ETags.matches(ifNoneMatch, category.version())) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).build();
        }
        return ResponseEntity.ok().eTag(etag).cacheControl(CacheControl.noCache().cachePrivate()).body(category);
    }

    /**
     * @param pageable {@code ?page=&size=&sort=}; default sorted by name
     * @return <b>200 OK</b> with one page of categories
     */
    @Operation(summary = "List categories (page, sort)")
    @GetMapping
    public ResponseEntity<PageResponse<CategoryResponse>> list(
            @ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        Page<CategoryResponse> page = categoryService.list(pageable);
        return ResponseEntity.ok()
                .header(ProductController.TOTAL_COUNT_HEADER, String.valueOf(page.getTotalElements()))
                .body(PageResponse.from(page, c -> c));
    }

    /**
     * Nested sub-resource: the products of one category.
     *
     * @param id       category id
     * @param pageable paging and sorting
     * @return <b>200 OK</b> with one page of products, or 404 if the category does not exist
     */
    @Operation(summary = "List the products of a category")
    @GetMapping("/{id}/products")
    public ResponseEntity<PageResponse<ProductResponse>> products(
            @PathVariable @Positive Long id,
            @ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        categoryService.getById(id);   // 404 for an unknown category instead of an empty page
        Page<ProductResponse> page = productService.search(
                new ProductSearchCriteria(null, id, null, null, null), pageable);
        return ResponseEntity.ok()
                .header(ProductController.TOTAL_COUNT_HEADER, String.valueOf(page.getTotalElements()))
                .body(PageResponse.from(page, p -> p));
    }

    /**
     * @return <b>200 OK</b> with product count and inventory value per category (native SQL query)
     */
    @Operation(summary = "Product count and inventory value per category (native query)")
    @GetMapping("/stats")
    public List<CategoryStatsResponse> stats() {
        // Returning the body directly (no ResponseEntity) means 200 OK with default headers.
        return categoryService.stats();
    }

    /**
     * @param id      category id
     * @param ifMatch optional {@code If-Match} ETag
     * @param request validated body
     * @return <b>200 OK</b> with the new {@code ETag}
     */
    @Operation(summary = "Replace a category (PUT)")
    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CategoryResponse> update(
            @PathVariable Long id,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody CategoryRequest request) {
        CategoryResponse updated = categoryService.update(id, request, ETags.parseIfMatch(ifMatch));
        return ResponseEntity.ok().eTag(ETags.of(updated.version())).body(updated);
    }

    /**
     * @param id      category id
     * @param ifMatch optional {@code If-Match} ETag
     * @return <b>204 No Content</b>; 409 if the category still has products
     */
    @Operation(summary = "Delete a category without products")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        categoryService.delete(id, ETags.parseIfMatch(ifMatch));
        return ResponseEntity.noContent().build();
    }
}
