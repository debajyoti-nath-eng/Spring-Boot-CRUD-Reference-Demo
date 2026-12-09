package com.example.crudreference.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.xpath;

import com.example.crudreference.config.CorrelationIdFilter;
import com.example.crudreference.dto.ProductRequest;
import com.example.crudreference.dto.ProductResponse;
import com.example.crudreference.dto.ProductSearchCriteria;
import com.example.crudreference.dto.ProductSummaryResponse;
import com.example.crudreference.entity.ProductStatus;
import com.example.crudreference.exception.ConflictException;
import com.example.crudreference.exception.InvalidReferenceException;
import com.example.crudreference.exception.PreconditionFailedException;
import com.example.crudreference.exception.ResourceNotFoundException;
import com.example.crudreference.service.ProductService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * <b>Web slice test</b> of {@link ProductController}.
 *
 * <ul>
 *   <li><b>{@code @WebMvcTest}</b> starts only the MVC layer: controllers, {@code @ControllerAdvice},
 *       filters, converters and validation; no JPA, no database, no services.</li>
 *   <li><b>{@code @MockitoBean}</b> (Spring Framework 6.2+, replaces the deprecated {@code @MockBean}) puts a
 *       Mockito mock of {@link ProductService} into that context.</li>
 *   <li><b>{@link MockMvc}</b> sends fake HTTP requests through the real {@code DispatcherServlet}, so URL
 *       mapping, JSON (de)serialisation, status codes, headers and error bodies are all tested.</li>
 * </ul>
 */
@WebMvcTest(ProductController.class)
class ProductControllerTest {

    private static final String BASE = "/api/v1/products";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @MockitoBean
    private ProductService productService;

    private static ProductResponse response(long id, long version) {
        return new ProductResponse(id, "ELE-1234", "Speaker", "Loud", new BigDecimal("49.99"), 25,
                ProductStatus.ACTIVE, 1L, "Electronics", version, Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-02T00:00:00Z"));
    }

    private static ProductRequest validRequest() {
        return new ProductRequest("ELE-1234", "Speaker", "Loud", new BigDecimal("49.99"), 25, null, 1L);
    }

    // ---------------------------------------------------------------- POST

    @Test
    void createReturns201WithLocationETagAndBody() throws Exception {
        when(productService.create(any())).thenReturn(response(42L, 0L));

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(validRequest())))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "http://localhost/api/v1/products/42"))
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
                .andExpect(header().exists(CorrelationIdFilter.HEADER))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.categoryName").value("Electronics"));
    }

    @Test
    void createWithInvalidBodyReturns400ProblemDetailWithFieldErrors() throws Exception {
        String body = """
                {"sku":"bad","name":"","price":-1,"stock":-5}
                """;

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.type").value("urn:problem-type:validation-error"))
                .andExpect(jsonPath("$.errors[?(@.field == 'sku')].message", hasItem(containsString("ABC-1234"))))
                .andExpect(jsonPath("$.errors[?(@.field == 'categoryId')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field == 'price')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field == 'stock')]").exists())
                .andExpect(jsonPath("$.correlationId").exists())
                .andExpect(jsonPath("$.trace").doesNotExist());
        verifyNoInteractions(productService);
    }

    @Test
    void createWithMalformedJsonReturns400() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void createWithWrongContentTypeReturns415() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void createMapsServiceExceptionsToStatusCodes() throws Exception {
        String body = json.writeValueAsString(validRequest());
        when(productService.create(any())).thenThrow(new ConflictException("A product with SKU 'ELE-1234' already exists"));
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("ELE-1234")));

        doThrow(new InvalidReferenceException("categoryId", 99)).when(productService).create(any());
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnprocessableEntity());

        doThrow(new DataIntegrityViolationException("duplicate key secret SQL")).when(productService).create(any());
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(containsString("SQL"))));
    }

    // ---------------------------------------------------------------- GET by id

    @Test
    void getByIdReturnsETagAndCacheControl() throws Exception {
        when(productService.getById(42L)).thenReturn(response(42L, 3L));

        mvc.perform(get(BASE + "/42").header(CorrelationIdFilter.HEADER, "test-123"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"3\""))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-cache")))
                .andExpect(header().string(CorrelationIdFilter.HEADER, "test-123"))
                .andExpect(jsonPath("$.sku").value("ELE-1234"));
    }

    @Test
    void getByIdWithMatchingIfNoneMatchReturns304() throws Exception {
        when(productService.getById(42L)).thenReturn(response(42L, 3L));

        mvc.perform(get(BASE + "/42").header(HttpHeaders.IF_NONE_MATCH, "\"3\""))
                .andExpect(status().isNotModified())
                .andExpect(content().string(""));
    }

    @Test
    void getByIdHonoursAcceptXml() throws Exception {
        when(productService.getById(42L)).thenReturn(response(42L, 3L));

        mvc.perform(get(BASE + "/42").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(xpath("/ProductResponse/sku").string("ELE-1234"));
    }

    @Test
    void getByIdWithUnsupportedAcceptReturns406() throws Exception {
        mvc.perform(get(BASE + "/42").accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isNotAcceptable());
    }

    @Test
    void getByIdUnknownReturns404AndUnsafeCorrelationIdIsReplaced() throws Exception {
        when(productService.getById(9L)).thenThrow(new ResourceNotFoundException("Product", 9L));

        mvc.perform(get(BASE + "/9").header(CorrelationIdFilter.HEADER, "bad\r\nvalue"))
                .andExpect(status().isNotFound())
                .andExpect(header().string(CorrelationIdFilter.HEADER, matchesPattern("[0-9a-f-]{36}")))
                .andExpect(jsonPath("$.title").value("Resource not found"));
    }

    @Test
    void getByIdWithNonPositiveIdReturns400() throws Exception {
        mvc.perform(get(BASE + "/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("id"));
    }

    @Test
    void getByIdWithNonNumericIdReturns400() throws Exception {
        mvc.perform(get(BASE + "/abc")).andExpect(status().isBadRequest());
    }

    @Test
    void unexpectedErrorReturnsGeneric500WithoutDetails() throws Exception {
        when(productService.getById(1L)).thenThrow(new IllegalStateException("internal detail: table PRODUCT_SECRET_COLUMN"));

        mvc.perform(get(BASE + "/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(containsString("PRODUCT_SECRET_COLUMN"))))
                .andExpect(jsonPath("$.correlationId").exists());
    }

    // ---------------------------------------------------------------- GET list / queries

    @Test
    void searchPassesFiltersAndPageableAndSetsTotalCount() throws Exception {
        Pageable expected = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "price"));
        when(productService.search(any(), eq(expected)))
                .thenReturn(new PageImpl<>(List.of(response(1L, 0L)), expected, 6));

        mvc.perform(get(BASE).param("name", "spe").param("categoryId", "1").param("status", "ACTIVE")
                        .param("minPrice", "1").param("maxPrice", "100")
                        .param("page", "1").param("size", "5").param("sort", "price,desc"))
                .andExpect(status().isOk())
                .andExpect(header().string(ProductController.TOTAL_COUNT_HEADER, "6"))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.sort").value("price: DESC"));
        verify(productService).search(eq(new ProductSearchCriteria("spe", 1L, ProductStatus.ACTIVE,
                new BigDecimal("1"), new BigDecimal("100"))), eq(expected));
    }

    @Test
    void searchRejectsInvalidParameters() throws Exception {
        mvc.perform(get(BASE).param("categoryId", "-1").param("minPrice", "-5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(2)));
        mvc.perform(get(BASE).param("status", "UNKNOWN")).andExpect(status().isBadRequest());
    }

    @Test
    void getBySkuValidatesFormat() throws Exception {
        when(productService.getBySku("ELE-1234")).thenReturn(response(1L, 0L));

        mvc.perform(get(BASE + "/sku/ELE-1234")).andExpect(status().isOk()).andExpect(header().string("ETag", "\"0\""));
        mvc.perform(get(BASE + "/sku/nope")).andExpect(status().isBadRequest());
    }

    @Test
    void summariesAndLowStock() throws Exception {
        when(productService.summaries(eq(ProductStatus.ACTIVE), any()))
                .thenReturn(new PageImpl<>(List.of(new ProductSummaryResponse(1L, "ELE-1234", "Speaker", BigDecimal.TEN))));
        when(productService.lowStock(eq(10), any())).thenReturn(new PageImpl<>(List.of(response(1L, 0L))));

        mvc.perform(get(BASE + "/summaries"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("max-age=30")))
                .andExpect(jsonPath("$.content[0].sku").value("ELE-1234"));
        mvc.perform(get(BASE + "/low-stock")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get(BASE + "/low-stock").param("threshold", "5000")).andExpect(status().isBadRequest());
    }

    // ---------------------------------------------------------------- PUT / PATCH / DELETE

    @Test
    void putUsesOnUpdateGroupSoStatusIsRequired() throws Exception {
        mvc.perform(put(BASE + "/42").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(validRequest())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("status"));
    }

    @Test
    void putPassesIfMatchVersionAndReturnsNewETag() throws Exception {
        ProductRequest req = new ProductRequest("ELE-1234", "Speaker", null, BigDecimal.ONE, 1, ProductStatus.ACTIVE, 1L);
        when(productService.replace(eq(42L), any(), eq(3L))).thenReturn(response(42L, 4L));

        mvc.perform(put(BASE + "/42").header(HttpHeaders.IF_MATCH, "\"3\"")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"4\""));
    }

    @Test
    void putWithStaleOrGarbageIfMatchReturns412() throws Exception {
        ProductRequest req = new ProductRequest("ELE-1234", "Speaker", null, BigDecimal.ONE, 1, ProductStatus.ACTIVE, 1L);
        when(productService.replace(eq(42L), any(), eq(1L))).thenThrow(new PreconditionFailedException(1, 4));

        mvc.perform(put(BASE + "/42").header(HttpHeaders.IF_MATCH, "W/\"1\"")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(req)))
                .andExpect(status().isPreconditionFailed());
        mvc.perform(put(BASE + "/42").header(HttpHeaders.IF_MATCH, "\"abc\"")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(req)))
                .andExpect(status().isPreconditionFailed());
    }

    @Test
    void patchAcceptsMergePatchAndOnlyValidatesSentFields() throws Exception {
        when(productService.patch(eq(42L), any(), isNull())).thenReturn(response(42L, 1L));

        mvc.perform(patch(BASE + "/42").contentType("application/merge-patch+json").content("{\"price\": 19.99}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""));
        mvc.perform(patch(BASE + "/42").contentType(MediaType.APPLICATION_JSON).content("{\"sku\": \"x\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchConcurrentModificationReturns409() throws Exception {
        when(productService.patch(eq(42L), any(), any()))
                .thenThrow(new ObjectOptimisticLockingFailureException("Product", 42L));

        mvc.perform(patch(BASE + "/42").contentType(MediaType.APPLICATION_JSON).content("{\"stock\": 1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:problem-type:concurrent-modification"));
    }

    @Test
    void deleteReturns204AndPassesIfMatch() throws Exception {
        mvc.perform(delete(BASE + "/42").header(HttpHeaders.IF_MATCH, "\"2\""))
                .andExpect(status().isNoContent());
        verify(productService).delete(42L, 2L);

        mvc.perform(delete(BASE + "/43").header(HttpHeaders.IF_MATCH, "*")).andExpect(status().isNoContent());
        verify(productService).delete(43L, null);
    }

    @Test
    void wrongHttpMethodReturns405() throws Exception {
        mvc.perform(post(BASE + "/42").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void sortingByUnknownPropertyReturns400() throws Exception {
        when(productService.search(any(), any()))
                .thenThrow(new org.springframework.data.mapping.PropertyReferenceException("nope",
                        org.springframework.data.util.TypeInformation.of(ProductResponse.class), List.of()));

        mvc.perform(get(BASE).param("sort", "nope"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:problem-type:invalid-sort"));
    }
}
