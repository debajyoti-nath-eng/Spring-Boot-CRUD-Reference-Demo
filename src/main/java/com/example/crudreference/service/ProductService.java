package com.example.crudreference.service;

import static com.example.crudreference.repository.ProductSpecifications.hasStatus;
import static com.example.crudreference.repository.ProductSpecifications.inCategory;
import static com.example.crudreference.repository.ProductSpecifications.nameContains;
import static com.example.crudreference.repository.ProductSpecifications.priceBetween;

import com.example.crudreference.dto.ProductRequest;
import com.example.crudreference.dto.ProductResponse;
import com.example.crudreference.dto.ProductSearchCriteria;
import com.example.crudreference.dto.ProductSummaryResponse;
import com.example.crudreference.entity.Category;
import com.example.crudreference.entity.Product;
import com.example.crudreference.entity.ProductStatus;
import com.example.crudreference.exception.ConflictException;
import com.example.crudreference.exception.InvalidReferenceException;
import com.example.crudreference.exception.ResourceNotFoundException;
import com.example.crudreference.mapper.ProductMapper;
import com.example.crudreference.repository.CategoryRepository;
import com.example.crudreference.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * <b>Service layer</b> for products: business rules, transactions and the bridge between DTOs and
 * repositories.
 *
 * <p>Shows {@code @Transactional} (read-only by default, read-write on writes), combining
 * {@link Specification}s for dynamic filtering, <b>{@code Pageable}</b> for paging/sorting, projections,
 * and two layers of concurrency protection:</p>
 * <ol>
 *   <li><b>{@code If-Match} precondition</b>: the version the client last saw must equal the current one,
 *       otherwise 412. This catches "lost updates" between the client's GET and its PUT.</li>
 *   <li><b>{@code @Version}</b>: Hibernate's {@code WHERE version = ?} catches two transactions racing on the
 *       server; the loser gets 409.</li>
 * </ol>
 * <p>Entities never leave this class: the mapper converts them inside the transaction, where lazy
 * relationships can still be loaded ({@code spring.jpa.open-in-view=false}).</p>
 */
@Service
@Transactional(readOnly = true)
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    private static final String RESOURCE = "Product";

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductMapper mapper;

    /**
     * @param productRepository  product data access
     * @param categoryRepository category data access (to resolve {@code categoryId})
     * @param mapper             entity/DTO mapper
     */
    public ProductService(ProductRepository productRepository, CategoryRepository categoryRepository,
                          ProductMapper mapper) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.mapper = mapper;
    }

    /**
     * Creates a product (POST).
     *
     * @param request request validated with the {@code OnCreate} group
     * @return the saved product
     * @throws ConflictException          if the SKU is taken
     * @throws InvalidReferenceException  if {@code categoryId} does not exist
     */
    @Transactional
    public ProductResponse create(ProductRequest request) {
        if (productRepository.existsBySku(request.sku())) {
            throw new ConflictException("A product with SKU '" + request.sku() + "' already exists");
        }
        Category category = resolveCategory(request.categoryId());
        Product saved = productRepository.saveAndFlush(mapper.toEntity(request, category));
        log.info("Created product id={} categoryId={}", saved.getId(), category.getId());
        return mapper.toResponse(saved);
    }

    /**
     * @param id product id
     * @return the product
     * @throws ResourceNotFoundException if it does not exist
     */
    public ProductResponse getById(Long id) {
        return mapper.toResponse(findOrThrow(id));
    }

    /**
     * Looks a product up by SKU (derived query {@code findBySku}).
     *
     * @param sku stock-keeping unit
     * @return the product
     * @throws ResourceNotFoundException if no product has that SKU
     */
    public ProductResponse getBySku(String sku) {
        return productRepository.findBySku(sku)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE + " SKU", sku));
    }

    /**
     * Searches products: every non-null criterion becomes a {@link Specification}, and
     * {@link Specification#allOf} AND-combines them (null specifications are ignored).
     *
     * @param criteria optional filters
     * @param pageable paging and sorting
     * @return one page of matching products
     */
    public Page<ProductResponse> search(ProductSearchCriteria criteria, Pageable pageable) {
        Specification<Product> spec = Specification.allOf(
                nameContains(criteria.name()),
                inCategory(criteria.categoryId()),
                hasStatus(criteria.status()),
                priceBetween(criteria.minPrice(), criteria.maxPrice()));
        return productRepository.findAll(spec, pageable).map(mapper::toResponse);
    }

    /**
     * Lightweight list using an <b>interface projection</b>.
     *
     * @param status   status filter
     * @param pageable paging and sorting
     * @return one page of summaries
     */
    public Page<ProductSummaryResponse> summaries(ProductStatus status, Pageable pageable) {
        return productRepository.findByStatus(status, pageable).map(mapper::toSummary);
    }

    /**
     * Active products whose stock is at or below a threshold (<b>JPQL {@code @Query}</b>).
     *
     * @param threshold stock threshold
     * @param pageable  paging and sorting
     * @return one page of products
     */
    public Page<ProductResponse> lowStock(int threshold, Pageable pageable) {
        return productRepository.findLowStock(threshold, ProductStatus.ACTIVE, pageable).map(mapper::toResponse);
    }

    /**
     * Replaces a product (PUT): every editable field is overwritten.
     *
     * @param id              product id
     * @param request         request validated with the {@code OnUpdate} group
     * @param expectedVersion version from {@code If-Match}, or {@code null} to skip the check
     * @return the updated product with its new version
     */
    @Transactional
    public ProductResponse replace(Long id, ProductRequest request, Long expectedVersion) {
        Product product = findOrThrow(id);
        CategoryService.checkVersion(product.getVersion(), expectedVersion);
        ensureSkuFree(request.sku(), id);
        mapper.replace(product, request, resolveCategory(request.categoryId()));
        return save(product, "Replaced");
    }

    /**
     * Partially updates a product (PATCH): only fields present in the request change.
     *
     * @param id              product id
     * @param request         request validated with the {@code OnPatch} group
     * @param expectedVersion version from {@code If-Match}, or {@code null} to skip the check
     * @return the updated product with its new version
     */
    @Transactional
    public ProductResponse patch(Long id, ProductRequest request, Long expectedVersion) {
        Product product = findOrThrow(id);
        CategoryService.checkVersion(product.getVersion(), expectedVersion);
        if (request.sku() != null) {
            ensureSkuFree(request.sku(), id);
        }
        Category category = request.categoryId() == null ? null : resolveCategory(request.categoryId());
        mapper.patch(product, request, category);
        return save(product, "Patched");
    }

    /**
     * Deletes a product.
     *
     * @param id              product id
     * @param expectedVersion version from {@code If-Match}, or {@code null}
     */
    @Transactional
    public void delete(Long id, Long expectedVersion) {
        Product product = findOrThrow(id);
        CategoryService.checkVersion(product.getVersion(), expectedVersion);
        productRepository.delete(product);
        log.info("Deleted product id={}", product.getId());
    }

    private ProductResponse save(Product product, String action) {
        // saveAndFlush runs the UPDATE now, so the new @Version and @LastModifiedDate are in the response,
        // and an optimistic-lock failure surfaces here rather than at commit.
        Product saved = productRepository.saveAndFlush(product);
        log.info("{} product id={} version={}", action, saved.getId(), saved.getVersion());
        return mapper.toResponse(saved);
    }

    private void ensureSkuFree(String sku, Long id) {
        if (productRepository.existsBySkuAndIdNot(sku, id)) {
            throw new ConflictException("A product with SKU '" + sku + "' already exists");
        }
    }

    private Category resolveCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new InvalidReferenceException("categoryId", categoryId));
    }

    private Product findOrThrow(Long id) {
        return productRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }
}
