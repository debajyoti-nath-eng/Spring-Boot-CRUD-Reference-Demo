package com.example.crudreference.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * <b>Request DTO</b> for creating or replacing a category.
 *
 * <p>DTOs (Data Transfer Objects) decouple the public JSON contract from the JPA entity, so clients can
 * never set server-owned fields such as {@code id}, {@code version} or audit columns ("mass assignment").
 * A Java {@code record} is immutable and gives a constructor, accessors, {@code equals} and
 * {@code toString} for free.</p>
 *
 * <p><b>Bean Validation:</b> the constraints are checked when the controller parameter is annotated with
 * {@code @Valid}; failures become an HTTP 400 {@code ProblemDetail}.</p>
 *
 * @param name        unique name, 1&ndash;100 characters
 * @param description optional, up to 500 characters
 */
@Schema(description = "Data needed to create or replace a category")
public record CategoryRequest(
        @Schema(example = "Garden")
        @NotBlank @Size(max = 100) String name,
        @Schema(example = "Tools and plants")
        @Size(max = 500) String description) {
}
