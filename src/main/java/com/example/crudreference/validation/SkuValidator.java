package com.example.crudreference.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

/**
 * <b>Bean Validation feature: {@link ConstraintValidator}</b>, the logic behind {@link Sku @Sku}.
 *
 * <p>Hibernate Validator creates this class itself (it may also be a Spring bean with injected
 * dependencies). The regular expression is pre-compiled once and is linear-time (no nested quantifiers),
 * so it cannot be abused for ReDoS.</p>
 */
public class SkuValidator implements ConstraintValidator<Sku, String> {

    private static final Pattern SKU_PATTERN = Pattern.compile("^[A-Z]{3}-\\d{4,8}$");

    /**
     * @param value   the SKU to check
     * @param context validator context (unused; the default message is enough)
     * @return {@code true} if the value is {@code null} or matches the SKU format
     */
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value == null || SKU_PATTERN.matcher(value).matches();
    }
}
