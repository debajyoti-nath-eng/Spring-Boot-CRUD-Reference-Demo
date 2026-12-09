package com.example.crudreference.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * <b>Bean Validation feature: a custom constraint annotation.</b>
 *
 * <p>A SKU must be three upper-case letters, a dash and 4&ndash;8 digits, e.g. {@code ELE-1001}. The rule is
 * implemented by {@link SkuValidator}, linked through {@code @Constraint(validatedBy = ...)}. Like the
 * built-in constraints, {@code null} is considered valid: combine with {@code @NotBlank} when the value is
 * required.</p>
 *
 * <p>Every constraint annotation must declare {@code message}, {@code groups} and {@code payload}.</p>
 */
@Documented
@Constraint(validatedBy = SkuValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface Sku {

    /** @return error message; may be a key in ValidationMessages.properties */
    String message() default "must look like ABC-1234 (3 upper-case letters, a dash, 4 to 8 digits)";

    /** @return validation groups this constraint belongs to */
    Class<?>[] groups() default {};

    /** @return extra metadata for clients of the Bean Validation API */
    Class<? extends Payload>[] payload() default {};
}
