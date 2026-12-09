package com.example.crudreference.dto;

import com.example.crudreference.entity.ProductStatus;
import com.example.crudreference.validation.Sku;
import com.example.crudreference.validation.ValidationGroups.OnCreate;
import com.example.crudreference.validation.ValidationGroups.OnUpdate;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * <b>Request DTO</b> shared by POST, PUT and PATCH for products, using <b>validation groups</b>.
 *
 * <p>Required-ness depends on the operation (see {@link com.example.crudreference.validation.ValidationGroups}):
 * {@code @NotBlank}/{@code @NotNull} list the groups in which a field is mandatory, while the format rules
 * (no {@code groups} attribute = {@code Default} group) apply to every operation whenever a value is present.
 * {@link Sku @Sku} is the project's own <b>custom constraint</b>.</p>
 *
 * <p>For PATCH, a {@code null} (or missing) field means "leave unchanged".</p>
 *
 * @param sku         stock-keeping unit, e.g. {@code ELE-1001}
 * @param name        display name
 * @param description optional description
 * @param price       unit price, 0.00 &ndash; 1,000,000.00, two decimals at most
 * @param stock       units in stock, 0 &ndash; 1,000,000
 * @param status      lifecycle status; optional on create (defaults to ACTIVE), required on PUT
 * @param categoryId  id of an existing category
 */
@Schema(description = "Product data. Required fields depend on the operation: POST, PUT or PATCH")
public record ProductRequest(
        @Schema(example = "ELE-1234")
        @NotBlank(groups = {OnCreate.class, OnUpdate.class}) @Sku String sku,

        @Schema(example = "Bluetooth Speaker")
        @NotBlank(groups = {OnCreate.class, OnUpdate.class}) @Size(min = 2, max = 150) String name,

        @Schema(example = "Portable, waterproof")
        @Size(max = 1000) String description,

        @Schema(example = "49.99")
        @NotNull(groups = {OnCreate.class, OnUpdate.class})
        @DecimalMin("0.00") @DecimalMax("1000000.00") @Digits(integer = 7, fraction = 2) BigDecimal price,

        @Schema(example = "25")
        @NotNull(groups = {OnCreate.class, OnUpdate.class}) @PositiveOrZero @Max(1_000_000) Integer stock,

        @Schema(example = "ACTIVE")
        @NotNull(groups = OnUpdate.class) ProductStatus status,

        @Schema(example = "1")
        @NotNull(groups = {OnCreate.class, OnUpdate.class}) @Positive Long categoryId) {
}
