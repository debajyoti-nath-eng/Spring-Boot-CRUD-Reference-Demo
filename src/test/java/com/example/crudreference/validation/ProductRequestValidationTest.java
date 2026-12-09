package com.example.crudreference.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.crudreference.dto.ProductRequest;
import com.example.crudreference.entity.ProductStatus;
import com.example.crudreference.validation.ValidationGroups.OnCreate;
import com.example.crudreference.validation.ValidationGroups.OnPatch;
import com.example.crudreference.validation.ValidationGroups.OnUpdate;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests the Bean Validation rules of {@link ProductRequest} directly with a {@link Validator}, without Spring,
 * showing how <b>validation groups</b> change which constraints run, and testing the custom
 * {@link Sku @Sku} constraint.
 */
class ProductRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void init() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void close() {
        factory.close();
    }

    private static Set<String> invalidFields(ProductRequest request, Class<?> group) {
        Set<ConstraintViolation<ProductRequest>> violations = validator.validate(request, group);
        return violations.stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
    }

    private static final ProductRequest EMPTY = new ProductRequest(null, null, null, null, null, null, null);

    @Test
    void createRequiresEverythingExceptStatusAndDescription() {
        assertThat(invalidFields(EMPTY, OnCreate.class))
                .containsExactlyInAnyOrder("sku", "name", "price", "stock", "categoryId");
    }

    @Test
    void updateAlsoRequiresStatus() {
        assertThat(invalidFields(EMPTY, OnUpdate.class))
                .containsExactlyInAnyOrder("sku", "name", "price", "stock", "status", "categoryId");
    }

    @Test
    void patchRequiresNothingButStillChecksFormats() {
        assertThat(invalidFields(EMPTY, OnPatch.class)).isEmpty();

        ProductRequest bad = new ProductRequest("abc", "x", null, new BigDecimal("1.234"), -1, null, 0L);
        assertThat(invalidFields(bad, OnPatch.class))
                .containsExactlyInAnyOrder("sku", "name", "price", "stock", "categoryId");
    }

    @Test
    void validCreateRequestPasses() {
        ProductRequest ok = new ProductRequest("ELE-1234", "Speaker", null, new BigDecimal("10.50"), 0,
                ProductStatus.ACTIVE, 1L);
        assertThat(invalidFields(ok, OnCreate.class)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ELE-1234", "ABC-12345678"})
    void skuValidatorAccepts(String sku) {
        assertThat(new SkuValidator().isValid(sku, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ele-1234", "EL-1234", "ELE-123", "ELE-123456789", "ELE1234", "ELE-12a4", ""})
    void skuValidatorRejects(String sku) {
        assertThat(new SkuValidator().isValid(sku, null)).isFalse();
    }

    @Test
    void skuValidatorTreatsNullAsValid() {
        assertThat(new SkuValidator().isValid(null, null)).isTrue();
    }
}
