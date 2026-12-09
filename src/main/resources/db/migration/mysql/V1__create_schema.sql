-- MySQL 8 schema (AUTO_INCREMENT, DATETIME(6) stored as UTC). Flyway runs this once.
CREATE TABLE category (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    name               VARCHAR(100)  NOT NULL,
    description        VARCHAR(500),
    version            BIGINT        NOT NULL DEFAULT 0,
    created_at         DATETIME(6) NOT NULL,
    updated_at         DATETIME(6) NOT NULL,
    created_by         VARCHAR(100),
    last_modified_by   VARCHAR(100),
    CONSTRAINT uk_category_name UNIQUE (name)
);

CREATE TABLE product (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    sku                VARCHAR(20)   NOT NULL,
    name               VARCHAR(150)  NOT NULL,
    description        VARCHAR(1000),
    price              DECIMAL(12,2) NOT NULL,
    stock              INTEGER       NOT NULL,
    status             VARCHAR(20)   NOT NULL,
    category_id        BIGINT        NOT NULL,
    version            BIGINT        NOT NULL DEFAULT 0,
    created_at         DATETIME(6) NOT NULL,
    updated_at         DATETIME(6) NOT NULL,
    created_by         VARCHAR(100),
    last_modified_by   VARCHAR(100),
    CONSTRAINT uk_product_sku UNIQUE (sku),
    CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES category (id),
    CONSTRAINT ck_product_price CHECK (price >= 0),
    CONSTRAINT ck_product_stock CHECK (stock >= 0)
);

CREATE INDEX ix_product_category ON product (category_id);
CREATE INDEX ix_product_status ON product (status);
