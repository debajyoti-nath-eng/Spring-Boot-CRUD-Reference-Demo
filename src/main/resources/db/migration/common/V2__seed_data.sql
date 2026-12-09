-- Portable seed data (runs on H2, PostgreSQL and MySQL). Ids are looked up by name, never hard-coded.
INSERT INTO category (name, description, version, created_at, updated_at, created_by, last_modified_by)
VALUES ('Electronics', 'Gadgets, devices and accessories', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'flyway', 'flyway');
INSERT INTO category (name, description, version, created_at, updated_at, created_by, last_modified_by)
VALUES ('Books', 'Printed and digital books', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'flyway', 'flyway');
INSERT INTO category (name, description, version, created_at, updated_at, created_by, last_modified_by)
VALUES ('Home', 'Kitchen and household items', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'flyway', 'flyway');

INSERT INTO product (sku, name, description, price, stock, status, category_id, version, created_at, updated_at, created_by, last_modified_by)
VALUES ('ELE-1001', 'Wireless Mouse', 'Ergonomic 2.4 GHz mouse', 24.99, 150, 'ACTIVE',
        (SELECT id FROM category WHERE name = 'Electronics'), 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'flyway', 'flyway');
INSERT INTO product (sku, name, description, price, stock, status, category_id, version, created_at, updated_at, created_by, last_modified_by)
VALUES ('ELE-1002', 'USB-C Hub', '7-in-1 hub with HDMI', 39.50, 8, 'ACTIVE',
        (SELECT id FROM category WHERE name = 'Electronics'), 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'flyway', 'flyway');
INSERT INTO product (sku, name, description, price, stock, status, category_id, version, created_at, updated_at, created_by, last_modified_by)
VALUES ('ELE-1003', 'Mechanical Keyboard', 'Hot-swappable switches', 89.00, 0, 'INACTIVE',
        (SELECT id FROM category WHERE name = 'Electronics'), 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'flyway', 'flyway');
INSERT INTO product (sku, name, description, price, stock, status, category_id, version, created_at, updated_at, created_by, last_modified_by)
VALUES ('BOO-2001', 'Clean Code', 'A handbook of agile software craftsmanship', 32.00, 40, 'ACTIVE',
        (SELECT id FROM category WHERE name = 'Books'), 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'flyway', 'flyway');
INSERT INTO product (sku, name, description, price, stock, status, category_id, version, created_at, updated_at, created_by, last_modified_by)
VALUES ('BOO-2002', 'Effective Java', 'Best practices for the Java platform', 45.00, 5, 'ACTIVE',
        (SELECT id FROM category WHERE name = 'Books'), 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'flyway', 'flyway');
INSERT INTO product (sku, name, description, price, stock, status, category_id, version, created_at, updated_at, created_by, last_modified_by)
VALUES ('HOM-3001', 'French Press', 'Borosilicate glass, 1 litre', 19.75, 60, 'DISCONTINUED',
        (SELECT id FROM category WHERE name = 'Home'), 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'flyway', 'flyway');
