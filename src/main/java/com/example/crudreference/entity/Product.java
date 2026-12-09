package com.example.crudreference.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * A product that belongs to exactly one {@link Category}: the "many" side and owner of the relationship.
 *
 * <p><b>JPA feature: {@code @ManyToOne(fetch = LAZY)} + {@code @JoinColumn}.</b> This side holds the
 * foreign key column {@code category_id}. {@code @ManyToOne} is EAGER by default in JPA; making it LAZY
 * avoids loading the category when it is not needed. Where it <em>is</em> needed (listing products with
 * their category name) the repository uses {@code @EntityGraph} to fetch it in the same SQL query and
 * avoid the "N+1 selects" problem.</p>
 *
 * <p><b>Money:</b> {@link BigDecimal} with {@code precision/scale}, never {@code double}, to avoid
 * rounding errors.</p>
 */
@Entity
@Table(name = "product")
public class Product extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String sku;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private Integer stock;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    /** Required by JPA. Application code uses the setters (see {@code ProductMapper}). */
    public Product() {
        // for JPA and the mapper
    }

    /** @return database id, {@code null} until persisted */
    public Long getId() {
        return id;
    }

    /** @param id the id (unit tests only; the database generates it) */
    public void setId(Long id) {
        this.id = id;
    }

    /** @return unique stock-keeping unit, e.g. {@code ELE-1001} */
    public String getSku() {
        return sku;
    }

    /** @param sku unique stock-keeping unit */
    public void setSku(String sku) {
        this.sku = sku;
    }

    /** @return display name */
    public String getName() {
        return name;
    }

    /** @param name display name */
    public void setName(String name) {
        this.name = name;
    }

    /** @return optional description */
    public String getDescription() {
        return description;
    }

    /** @param description optional description */
    public void setDescription(String description) {
        this.description = description;
    }

    /** @return unit price */
    public BigDecimal getPrice() {
        return price;
    }

    /** @param price unit price, zero or more */
    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    /** @return units in stock */
    public Integer getStock() {
        return stock;
    }

    /** @param stock units in stock, zero or more */
    public void setStock(Integer stock) {
        this.stock = stock;
    }

    /** @return lifecycle status */
    public ProductStatus getStatus() {
        return status;
    }

    /** @param status lifecycle status */
    public void setStatus(ProductStatus status) {
        this.status = status;
    }

    /** @return owning category (lazy proxy until accessed inside a transaction) */
    public Category getCategory() {
        return category;
    }

    /** @param category owning category */
    public void setCategory(Category category) {
        this.category = category;
    }

    /** Id-based equality; see {@link Category#equals(Object)} for the reasoning. */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Product other)) {
            return false;
        }
        return id != null && id.equals(other.id);
    }

    /** Constant per class, so the hash does not change when the id is assigned on persist. */
    @Override
    public int hashCode() {
        return Objects.hash(Product.class);
    }

    @Override
    public String toString() {
        return "Product{id=" + id + ", sku='" + sku + "'}";
    }
}
