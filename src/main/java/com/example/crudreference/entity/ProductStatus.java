package com.example.crudreference.entity;

/**
 * Lifecycle status of a {@link Product}.
 *
 * <p><b>JPA feature: {@code @Enumerated(EnumType.STRING)}.</b> Stored as its name ("ACTIVE"), not as an
 * ordinal number, so re-ordering or adding constants never corrupts existing rows.</p>
 */
public enum ProductStatus {
    /** Visible and orderable. */
    ACTIVE,
    /** Temporarily hidden. */
    INACTIVE,
    /** No longer sold. */
    DISCONTINUED
}
