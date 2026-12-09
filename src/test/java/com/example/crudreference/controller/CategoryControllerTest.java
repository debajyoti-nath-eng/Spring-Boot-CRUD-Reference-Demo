package com.example.crudreference.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.crudreference.dto.CategoryResponse;
import com.example.crudreference.dto.CategoryStatsResponse;
import com.example.crudreference.dto.ProductResponse;
import com.example.crudreference.entity.ProductStatus;
import com.example.crudreference.exception.ConflictException;
import com.example.crudreference.exception.ResourceNotFoundException;
import com.example.crudreference.service.CategoryService;
import com.example.crudreference.service.ProductService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * {@code @WebMvcTest} slice for {@link CategoryController}; see {@code ProductControllerTest} for details.
 */
@WebMvcTest(CategoryController.class)
class CategoryControllerTest {

    private static final String BASE = "/api/v1/categories";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private CategoryService categoryService;
    @MockitoBean
    private ProductService productService;

    private static CategoryResponse category(long id, long version) {
        return new CategoryResponse(id, "Garden", "Tools", version, null, null, "system", "system");
    }

    @Test
    void createReturns201() throws Exception {
        when(categoryService.create(any())).thenReturn(category(5L, 0L));

        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Garden\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "http://localhost/api/v1/categories/5"))
                .andExpect(jsonPath("$.createdBy").value("system"));
    }

    @Test
    void createValidatesWithDefaultGroup() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("name"));
    }

    @Test
    void getByIdSupportsConditionalGet() throws Exception {
        when(categoryService.getById(5L)).thenReturn(category(5L, 2L));

        mvc.perform(get(BASE + "/5")).andExpect(status().isOk()).andExpect(header().string(HttpHeaders.ETAG, "\"2\""));
        mvc.perform(get(BASE + "/5").header(HttpHeaders.IF_NONE_MATCH, "\"1\", \"2\"")).andExpect(status().isNotModified());
    }

    @Test
    void listAndStats() throws Exception {
        when(categoryService.list(any())).thenReturn(new PageImpl<>(List.of(category(5L, 0L))));
        when(categoryService.stats()).thenReturn(List.of(new CategoryStatsResponse(5L, "Garden", 2, BigDecimal.TEN)));

        mvc.perform(get(BASE)).andExpect(status().isOk()).andExpect(header().string("X-Total-Count", "1"));
        mvc.perform(get(BASE + "/stats")).andExpect(status().isOk()).andExpect(jsonPath("$[0].productCount").value(2));
    }

    @Test
    void nestedProductsReturns404ForUnknownCategory() throws Exception {
        when(categoryService.getById(5L)).thenReturn(category(5L, 0L));
        when(productService.search(any(), any())).thenReturn(new PageImpl<>(List.of(new ProductResponse(1L, "ELE-1234",
                "n", null, BigDecimal.ONE, 1, ProductStatus.ACTIVE, 5L, "Garden", 0L, null, null))));
        when(categoryService.getById(6L)).thenThrow(new ResourceNotFoundException("Category", 6L));

        mvc.perform(get(BASE + "/5/products")).andExpect(status().isOk()).andExpect(jsonPath("$.content[0].categoryId").value(5));
        mvc.perform(get(BASE + "/6/products")).andExpect(status().isNotFound());
    }

    @Test
    void updateAndDelete() throws Exception {
        when(categoryService.update(eq(5L), any(), eq(0L))).thenReturn(category(5L, 1L));

        mvc.perform(put(BASE + "/5").header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Garden\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""));

        mvc.perform(delete(BASE + "/5")).andExpect(status().isNoContent());
        verify(categoryService).delete(5L, null);
    }

    @Test
    void deleteCategoryInUseReturns409() throws Exception {
        org.mockito.Mockito.doThrow(new ConflictException("Category 1 still has 3 product(s)"))
                .when(categoryService).delete(1L, null);

        mvc.perform(delete(BASE + "/1")).andExpect(status().isConflict());
    }
}
