package com.example.crudreference.service;

import com.example.crudreference.dto.CategoryRequest;
import com.example.crudreference.dto.CategoryResponse;
import com.example.crudreference.dto.CategoryStatsResponse;
import com.example.crudreference.entity.Category;
import com.example.crudreference.exception.ConflictException;
import com.example.crudreference.exception.PreconditionFailedException;
import com.example.crudreference.exception.ResourceNotFoundException;
import com.example.crudreference.mapper.CategoryMapper;
import com.example.crudreference.repository.CategoryRepository;
import com.example.crudreference.repository.ProductRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * <b>Service layer</b> for categories: business rules and transaction boundaries.
 *
 * <p><b>Spring feature: {@code @Service}</b> marks a component holding business logic; it is injected into
 * the controller through the constructor (constructor injection needs no {@code @Autowired} when there is a
 * single constructor, and makes the dependencies final and easy to mock in unit tests).</p>
 *
 * <p><b>Spring feature: {@code @Transactional}.</b> The class-level {@code readOnly = true} applies to every
 * query method (Hibernate skips dirty checking and the driver may route to a replica). Methods that write
 * override it with a plain {@code @Transactional}. Everything inside one method runs in one database
 * transaction and is rolled back on a {@code RuntimeException}.</p>
 */
@Service
@Transactional(readOnly = true)
public class CategoryService {

    private static final Logger log = LoggerFactory.getLogger(CategoryService.class);
    private static final String RESOURCE = "Category";

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CategoryMapper mapper;

    /**
     * @param categoryRepository category data access
     * @param productRepository  product data access (to check whether a category is still in use)
     * @param mapper             entity/DTO mapper
     */
    public CategoryService(CategoryRepository categoryRepository, ProductRepository productRepository,
                           CategoryMapper mapper) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.mapper = mapper;
    }

    /**
     * Creates a category after checking the name is unique (case-insensitive).
     *
     * @param request validated request
     * @return the saved category, including its generated id, version and audit fields
     * @throws ConflictException if the name is taken
     */
    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        if (categoryRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw new ConflictException("A category named '" + request.name().trim() + "' already exists");
        }
        Category saved = categoryRepository.saveAndFlush(mapper.toEntity(request));
        log.info("Created category id={}", saved.getId());
        return mapper.toResponse(saved);
    }

    /**
     * @param id category id
     * @return the category
     * @throws ResourceNotFoundException if it does not exist
     */
    public CategoryResponse getById(Long id) {
        return mapper.toResponse(findOrThrow(id));
    }

    /**
     * Lists categories using <b>{@code Pageable}</b> (page, size, sort) from the request.
     *
     * @param pageable paging and sorting
     * @return one page of categories
     */
    public Page<CategoryResponse> list(Pageable pageable) {
        return categoryRepository.findAll(pageable).map(mapper::toResponse);
    }

    /**
     * Replaces a category (PUT).
     *
     * @param id              category id
     * @param request         validated request
     * @param expectedVersion version from {@code If-Match}, or {@code null} to skip the check
     * @return the updated category with its new version
     */
    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request, Long expectedVersion) {
        Category category = findOrThrow(id);
        checkVersion(category.getVersion(), expectedVersion);
        String newName = request.name().trim();
        if (!newName.equalsIgnoreCase(category.getName()) && categoryRepository.existsByNameIgnoreCase(newName)) {
            throw new ConflictException("A category named '" + newName + "' already exists");
        }
        mapper.update(category, request);
        Category saved = categoryRepository.saveAndFlush(category);
        log.info("Updated category id={} version={}", saved.getId(), saved.getVersion());
        return mapper.toResponse(saved);
    }

    /**
     * Deletes a category that has no products.
     *
     * @param id              category id
     * @param expectedVersion version from {@code If-Match}, or {@code null}
     * @throws ConflictException if products still reference it
     */
    @Transactional
    public void delete(Long id, Long expectedVersion) {
        Category category = findOrThrow(id);
        checkVersion(category.getVersion(), expectedVersion);
        long products = productRepository.countByCategoryId(id);
        if (products > 0) {
            throw new ConflictException("Category " + id + " still has " + products + " product(s)");
        }
        categoryRepository.delete(category);
        log.info("Deleted category id={}", category.getId());
    }

    /**
     * Per-category statistics from a <b>native SQL query</b> with an interface projection.
     *
     * @return one entry per category
     */
    public List<CategoryStatsResponse> stats() {
        return categoryRepository.fetchCategoryStats().stream().map(mapper::toStats).toList();
    }

    private Category findOrThrow(Long id) {
        return categoryRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }

    static void checkVersion(Long actual, Long expected) {
        if (expected != null && !expected.equals(actual)) {
            throw new PreconditionFailedException(expected, actual == null ? -1 : actual);
        }
    }
}
