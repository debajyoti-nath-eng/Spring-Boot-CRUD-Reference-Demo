package com.example.crudreference.validation;

import jakarta.validation.groups.Default;

/**
 * <b>Bean Validation feature: validation groups.</b>
 *
 * <p>One request DTO ({@code ProductRequest}) is reused for POST, PUT and PATCH, but each operation needs
 * different rules:</p>
 * <ul>
 *   <li><b>{@link OnCreate}</b> (POST): sku, name, price, stock and categoryId are required; status is optional
 *       (defaults to ACTIVE).</li>
 *   <li><b>{@link OnUpdate}</b> (PUT, full replacement): everything above <em>and</em> status are required.</li>
 *   <li><b>{@link OnPatch}</b> (PATCH, partial update): nothing is required; only the fields sent are checked.</li>
 * </ul>
 * <p>"Required" constraints ({@code @NotBlank}, {@code @NotNull}) name the groups they belong to. Format
 * constraints ({@code @Size}, {@code @Sku}, {@code @DecimalMin} ...) have no group, i.e. the
 * {@link Default} group, and because every group below <em>extends</em> {@code Default} they apply to all
 * three operations. The controller selects a group with {@code @Validated(OnCreate.class)}.</p>
 */
public final class ValidationGroups {

    private ValidationGroups() {
    }

    /** Rules for creating a resource (HTTP POST). */
    public interface OnCreate extends Default {
    }

    /** Rules for replacing a resource (HTTP PUT). */
    public interface OnUpdate extends Default {
    }

    /** Rules for partially updating a resource (HTTP PATCH). */
    public interface OnPatch extends Default {
    }
}
