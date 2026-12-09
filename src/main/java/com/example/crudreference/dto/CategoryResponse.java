package com.example.crudreference.dto;

import java.time.Instant;

/**
 * <b>Response DTO</b> for a category, including the read-only auditing and version fields.
 *
 * @param id             database id
 * @param name           unique name
 * @param description    optional description
 * @param version        optimistic-locking version (also sent as the {@code ETag} header)
 * @param createdAt      creation time (auditing)
 * @param updatedAt      last update time (auditing)
 * @param createdBy      creator (auditing)
 * @param lastModifiedBy last modifier (auditing)
 */
public record CategoryResponse(
        Long id,
        String name,
        String description,
        Long version,
        Instant createdAt,
        Instant updatedAt,
        String createdBy,
        String lastModifiedBy) {
}
