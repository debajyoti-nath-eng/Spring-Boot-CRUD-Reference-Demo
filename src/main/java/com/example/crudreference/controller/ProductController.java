package com.example.crudreference.controller;

import com.example.crudreference.dto.PageResponse;
import com.example.crudreference.dto.ProductRequest;
import com.example.crudreference.dto.ProductResponse;
import com.example.crudreference.dto.ProductSearchCriteria;
import com.example.crudreference.dto.ProductSummaryResponse;
import com.example.crudreference.entity.ProductStatus;
import com.example.crudreference.service.ProductService;
import com.example.crudreference.validation.Sku;
import com.example.crudreference.validation.ValidationGroups.OnCreate;
import com.example.crudreference.validation.ValidationGroups.OnPatch;
import com.example.crudreference.validation.ValidationGroups.OnUpdate;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.net.URI;
import java.util.concurrent.TimeUnit;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST endpoints for products: the full CRUD set plus query examples.
 *
 * <p><b>Spring MVC features shown here</b></p>
 * <ul>
 *   <li><b>{@code @RestController}</b> = {@code @Controller} + {@code @ResponseBody}: return values are written
 *       to the response body by an {@code HttpMessageConverter} (Jackson JSON or XML).</li>
 *   <li><b>{@code @RequestMapping}</b> at class level sets the base path and the media types this controller
 *       {@code produces}; <b>{@code @GetMapping/@PostMapping/@PutMapping/@PatchMapping/@DeleteMapping}</b>
 *       map each HTTP method.</li>
 *   <li><b>{@code @PathVariable}</b> ({@code /{id}}), <b>{@code @RequestParam}</b> (filters),
 *       <b>{@code @RequestHeader}</b> ({@code If-Match}, {@code If-None-Match}),
 *       <b>{@code @RequestBody}</b> (JSON body).</li>
 *   <li><b>{@code ResponseEntity}</b> to control the status code (201, 200, 204, 304) and headers
 *       ({@code Location}, {@code ETag}, {@code Cache-Control}, {@code X-Total-Count}).</li>
 *   <li><b>Validation</b>: {@code @Validated(OnCreate.class)} etc. select a validation group for the body;
 *       constraint annotations directly on parameters ({@code @Positive Long id}) trigger Spring MVC's
 *       built-in method validation.</li>
 *   <li><b>{@code Pageable}</b> resolved from {@code ?page=0&size=20&sort=price,desc} with
 *       {@code @PageableDefault}.</li>
 * </ul>
 *
 * <p>Note: the POST/PUT/PATCH methods deliberately have no constraint annotations on their other
 * parameters. If they had, Spring would validate the body as part of method validation and the group
 * chosen with {@code @Validated(...)} on the parameter would not be used.</p>
 */
@RestController
@RequestMapping(path = "/api/v1/products", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@Tag(name = "Products", description = "CRUD, search, projections and optimistic locking for products")
public class ProductController {

    /** Custom response header with the total number of matching items (handy for clients and JMeter). */
    public static final String TOTAL_COUNT_HEADER = "X-Total-Count";
    static final String MERGE_PATCH_JSON = "application/merge-patch+json";

    private final ProductService productService;

    /**
     * Constructor injection: Spring passes the {@link ProductService} bean.
     *
     * @param productService business logic
     */
    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Creates a product.
     *
     * @param request body, validated with the {@code OnCreate} group
     * @return <b>201 Created</b> with a {@code Location} header pointing to the new resource and its {@code ETag}
     */
    @Operation(summary = "Create a product")
    @ApiResponse(responseCode = "201", description = "Created; Location header holds the new URL")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "409", description = "SKU already exists")
    @ApiResponse(responseCode = "422", description = "categoryId does not exist")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductResponse> create(@Validated(OnCreate.class) @RequestBody ProductRequest request) {
        ProductResponse created = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).eTag(ETags.of(created.version())).body(created);
    }

    /**
     * Reads one product. Supports conditional GET.
     *
     * @param id          product id (must be positive)
     * @param ifNoneMatch optional {@code If-None-Match} header with an ETag the client already has
     * @return <b>200 OK</b> with body and {@code ETag}, or <b>304 Not Modified</b> with no body
     */
    @Operation(summary = "Get a product by id",
            description = "Send If-None-Match with a previous ETag to get 304 Not Modified when nothing changed.")
    @ApiResponse(responseCode = "200", description = "Found")
    @ApiResponse(responseCode = "304", description = "Not modified since the given ETag")
    @ApiResponse(responseCode = "404", description = "No such product")
    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getById(
            @PathVariable @Positive Long id,
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
        ProductResponse product = productService.getById(id);
        String etag = ETags.of(product.version());
        CacheControl cacheControl = CacheControl.noCache().cachePrivate();   // may cache, must revalidate
        if (ETags.matches(ifNoneMatch, product.version())) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).cacheControl(cacheControl).build();
        }
        return ResponseEntity.ok().eTag(etag).cacheControl(cacheControl).body(product);
    }

    /**
     * Lists products with optional filters, paging and sorting.
     *
     * @param name       optional "name contains" filter (case-insensitive)
     * @param categoryId optional category filter
     * @param status     optional status filter
     * @param minPrice   optional lower price bound
     * @param maxPrice   optional upper price bound
     * @param pageable   {@code ?page=0&size=20&sort=name,asc}; defaults to 20 per page sorted by name
     * @return <b>200 OK</b> with one page and an {@code X-Total-Count} header
     */
    @Operation(summary = "Search products (filter, page, sort)")
    @GetMapping
    public ResponseEntity<PageResponse<ProductResponse>> search(
            @Parameter(description = "Case-insensitive 'name contains'")
            @RequestParam(required = false) @Size(max = 100) String name,
            @RequestParam(required = false) @Positive Long categoryId,
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) @DecimalMin("0.00") BigDecimal minPrice,
            @RequestParam(required = false) @DecimalMin("0.00") BigDecimal maxPrice,
            @ParameterObject @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        ProductSearchCriteria criteria = new ProductSearchCriteria(name, categoryId, status, minPrice, maxPrice);
        Page<ProductResponse> page = productService.search(criteria, pageable);
        return ResponseEntity.ok()
                .header(TOTAL_COUNT_HEADER, String.valueOf(page.getTotalElements()))
                .cacheControl(CacheControl.noStore())
                .body(PageResponse.from(page, p -> p));
    }

    /**
     * Finds a product by its SKU; shows a <b>custom constraint ({@code @Sku}) on a path variable</b>.
     *
     * @param sku stock-keeping unit, e.g. {@code ELE-1001}
     * @return <b>200 OK</b> with the product
     */
    @Operation(summary = "Get a product by SKU")
    @GetMapping("/sku/{sku}")
    public ResponseEntity<ProductResponse> getBySku(@PathVariable @Sku String sku) {
        ProductResponse product = productService.getBySku(sku);
        return ResponseEntity.ok().eTag(ETags.of(product.version())).body(product);
    }

    /**
     * Lightweight list from an <b>interface projection</b> (only id, sku, name, price are selected).
     *
     * @param status   status filter, default ACTIVE
     * @param pageable paging and sorting
     * @return <b>200 OK</b> with one page of summaries; may be cached for 30 seconds
     */
    @Operation(summary = "List product summaries (projection)")
    @GetMapping("/summaries")
    public ResponseEntity<PageResponse<ProductSummaryResponse>> summaries(
            @RequestParam(defaultValue = "ACTIVE") ProductStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        Page<ProductSummaryResponse> page = productService.summaries(status, pageable);
        return ResponseEntity.ok()
                .header(TOTAL_COUNT_HEADER, String.valueOf(page.getTotalElements()))
                .cacheControl(CacheControl.maxAge(30, TimeUnit.SECONDS).cachePublic())
                .body(PageResponse.from(page, s -> s));
    }

    /**
     * Active products running low on stock (<b>JPQL {@code @Query}</b>).
     *
     * @param threshold stock at or below this value, 0&ndash;1000 (default 10)
     * @param pageable  paging and sorting
     * @return <b>200 OK</b> with one page of products
     */
    @Operation(summary = "List active products with low stock (JPQL query)")
    @GetMapping("/low-stock")
    public ResponseEntity<PageResponse<ProductResponse>> lowStock(
            @RequestParam(defaultValue = "10") @Min(0) @Max(1000) int threshold,
            @ParameterObject @PageableDefault(size = 20, sort = "stock") Pageable pageable) {
        Page<ProductResponse> page = productService.lowStock(threshold, pageable);
        return ResponseEntity.ok()
                .header(TOTAL_COUNT_HEADER, String.valueOf(page.getTotalElements()))
                .body(PageResponse.from(page, p -> p));
    }

    /**
     * Replaces a product (full update).
     *
     * @param id      product id
     * @param ifMatch optional {@code If-Match} ETag; if sent and stale, the answer is 412
     * @param request body, validated with the {@code OnUpdate} group (all fields required)
     * @return <b>200 OK</b> with the updated product and its new {@code ETag}
     */
    @Operation(summary = "Replace a product (PUT)", description = "Send If-Match with the ETag you last read to avoid lost updates.")
    @ApiResponse(responseCode = "200", description = "Updated")
    @ApiResponse(responseCode = "412", description = "If-Match does not match the current ETag")
    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductResponse> replace(
            @PathVariable Long id,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Validated(OnUpdate.class) @RequestBody ProductRequest request) {
        ProductResponse updated = productService.replace(id, request, ETags.parseIfMatch(ifMatch));
        return ResponseEntity.ok().eTag(ETags.of(updated.version())).body(updated);
    }

    /**
     * Partially updates a product. Accepts {@code application/json} and {@code application/merge-patch+json}.
     *
     * @param id      product id
     * @param ifMatch optional {@code If-Match} ETag
     * @param request body with only the fields to change, validated with the {@code OnPatch} group
     * @return <b>200 OK</b> with the updated product and its new {@code ETag}
     */
    @Operation(summary = "Partially update a product (PATCH)")
    @PatchMapping(path = "/{id}", consumes = {MediaType.APPLICATION_JSON_VALUE, MERGE_PATCH_JSON})
    public ResponseEntity<ProductResponse> patch(
            @PathVariable Long id,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Validated(OnPatch.class) @RequestBody ProductRequest request) {
        ProductResponse updated = productService.patch(id, request, ETags.parseIfMatch(ifMatch));
        return ResponseEntity.ok().eTag(ETags.of(updated.version())).body(updated);
    }

    /**
     * Deletes a product.
     *
     * @param id      product id
     * @param ifMatch optional {@code If-Match} ETag
     * @return <b>204 No Content</b>
     */
    @Operation(summary = "Delete a product")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        productService.delete(id, ETags.parseIfMatch(ifMatch));
        return ResponseEntity.noContent().build();
    }
}
