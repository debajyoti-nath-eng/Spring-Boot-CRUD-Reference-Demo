# spring-boot-crud-reference

A small, fully tested **Spring Boot CRUD REST API** written as a learning reference.
Every Spring Web MVC, Spring Data JPA and Bean Validation feature it uses is labelled in the code's
JavaDoc, and the table in [Feature-to-file map](#feature-to-file-map) tells you where to find each one.

The domain is deliberately simple, a **Category 1 → N Product** catalogue, so the code can focus on the framework.

| | |
|---|---|
| Java | 17+ (built and tested with JDK 21) |
| Framework | Spring Boot 3.5 (Spring Framework 6.2, Spring Data JPA 3.5, Hibernate 6.6) |
| Database | H2 in-memory by default; PostgreSQL and MySQL profiles |
| Schema | Flyway migrations |
| API docs | springdoc-openapi (Swagger UI) |
| Tests | JUnit 5, Mockito, MockMvc, `@WebMvcTest`, `@DataJpaTest`, `@SpringBootTest`; JaCoCo ≥ 80 % line coverage gate |
| Load test | Apache JMeter plan in [`jmeter/`](jmeter/README.md) |
| License | [Apache-2.0](LICENSE) |

---

## Contents

1. [Quick start](#quick-start)
2. [Architecture](#architecture)
3. [Feature-to-file map](#feature-to-file-map)
4. [API reference](#api-reference)
5. [curl examples](#curl-examples)
6. [Error responses](#error-responses)
7. [Running against PostgreSQL or MySQL](#running-against-postgresql-or-mysql)
8. [Tests and coverage](#tests-and-coverage)
9. [Load testing with JMeter](#load-testing-with-jmeter)
10. [Code quality and security scans](#code-quality-and-security-scans)
11. [FOSS license compliance](#foss-license-compliance)
12. [Suggested learning path](#suggested-learning-path)

---

## Quick start

Prerequisites: JDK 17 or newer and Maven 3.9+. No database is needed.

```bash
git clone https://github.com/debajyoti-nath-eng/Spring-Boot-CRUD-Reference-Demo.git
cd Spring-Boot-CRUD-Reference-Demo
mvn spring-boot:run
```

Then open:

| URL | What |
|-----|------|
| http://localhost:8080/swagger-ui.html | Interactive API documentation (try every endpoint) |
| http://localhost:8080/v3/api-docs | OpenAPI 3 JSON |
| http://localhost:8080/api/v1/products | Product list (seeded with sample data) |
| http://localhost:8080/actuator/health | Health check |

Port 8080 busy? `SERVER_PORT=8090 mvn spring-boot:run` (PowerShell: `$env:SERVER_PORT=8090; mvn spring-boot:run`).

To build a runnable jar: `mvn verify` then `java -jar target/spring-boot-crud-reference-1.0.0-SNAPSHOT.jar`.

---

## Architecture

```
            HTTP (JSON / XML)
                  │
┌─────────────────▼──────────────────┐  config/CorrelationIdFilter   X-Correlation-Id + MDC
│ Servlet filters                    │  config/SecurityHeadersFilter nosniff, frame options, CSP
├────────────────────────────────────┤
│ controller   @RestController       │  HTTP only: mapping, headers, status codes, validation trigger
│   ▲ DTOs (dto)       ▲ errors      │  exception/GlobalExceptionHandler (@ControllerAdvice → ProblemDetail)
├───┼────────────────────────────────┤
│ service      @Service @Transactional│ business rules, transactions, If-Match checks
│   │ mapper (entity ⇄ DTO)          │
├───┼────────────────────────────────┤
│ repository   JpaRepository,        │  derived queries, @Query JPQL/native, Specification, projections
│              JpaSpecificationExecutor
├───┼────────────────────────────────┤
│ entity       @Entity               │  Category 1 ── N Product, auditing, @Version
└───┼────────────────────────────────┘
    ▼
 H2 / PostgreSQL / MySQL   ◄── Flyway (src/main/resources/db/migration)
```

**Rules the layers follow**

* Controllers never see entities, and repositories never see DTOs. The **mapper** converts between them inside
  the service's transaction, so lazy relationships work while `spring.jpa.open-in-view` stays `false`.
* Clients can only send the fields in the request DTOs, so `id`, `version` and the audit columns can't be
  set from outside (no mass assignment).
* Business errors are exceptions (`exception/*Exception`). One `@ControllerAdvice` turns them into
  RFC 9457 `ProblemDetail` responses, so controllers contain no try/catch.

### Package layout

```
src/main/java/com/example/crudreference
├── CrudReferenceApplication.java   @SpringBootApplication entry point
├── config/        JpaConfig (auditing), WebConfig (content negotiation), OpenApiConfig, filters
├── controller/    CategoryController, ProductController, ETags helper
├── dto/           request/response records, PageResponse, ProductSearchCriteria
├── entity/        AuditableEntity (@MappedSuperclass), Category, Product, ProductStatus
├── exception/     custom exceptions + GlobalExceptionHandler
├── mapper/        CategoryMapper, ProductMapper (hand-written; MapStruct would generate these)
├── repository/    CategoryRepository, ProductRepository, ProductSpecifications, projection interfaces
├── service/       CategoryService, ProductService
├── util/          LogSanitizer (log-injection protection)
└── validation/    @Sku custom constraint + SkuValidator, ValidationGroups
src/main/resources
├── application.yml, application-postgres.yml, application-mysql.yml
└── db/migration/{h2,postgresql,mysql}/V1__create_schema.sql, db/migration/common/V2__seed_data.sql
```

---

## Feature-to-file map

### Spring Web MVC / REST

| Feature | Where | Notes |
|---------|-------|-------|
| `@RestController`, `@RequestMapping(produces=…)` | [`ProductController`](src/main/java/com/example/crudreference/controller/ProductController.java), [`CategoryController`](src/main/java/com/example/crudreference/controller/CategoryController.java) | class-level base path and media types |
| `@GetMapping` `@PostMapping` `@PutMapping` `@PatchMapping` `@DeleteMapping` | same | one method per HTTP verb |
| `@PathVariable` | `getById(@PathVariable @Positive Long id)` | with a constraint, so `/products/0` gives 400 |
| `@RequestParam` (optional, defaults, constraints) | `ProductController.search`, `lowStock` | `required = false`, `defaultValue`, `@Min/@Max/@DecimalMin/@Size` |
| `@RequestHeader` | `If-Match`, `If-None-Match` parameters | optional headers |
| `@RequestBody` | create / update / patch | JSON → record DTO |
| `ResponseEntity` + status codes | all controllers | 200, 201, 204, 304, 400, 404, 406, 409, 412, 415, 422, 500 |
| `Location` header on 201 | `create(...)` | `ServletUriComponentsBuilder.fromCurrentRequest()` |
| ETag / `If-None-Match` → 304 | `getById(...)`, [`ETags`](src/main/java/com/example/crudreference/controller/ETags.java) | ETag = entity `@Version` |
| ETag / `If-Match` → 412 | `replace`, `patch`, `delete` + `CategoryService.checkVersion` | optimistic locking over HTTP |
| `Cache-Control` | `getById` (`no-cache, private`), `summaries` (`max-age=30, public`), `search` (`no-store`) | `CacheControl` builder |
| Custom headers | `X-Total-Count` (lists), `X-Correlation-Id` ([`CorrelationIdFilter`](src/main/java/com/example/crudreference/config/CorrelationIdFilter.java)) | correlation id also in every log line and error body |
| PUT vs PATCH | [`ProductMapper.replace`](src/main/java/com/example/crudreference/mapper/ProductMapper.java) vs `patch` | PATCH accepts `application/merge-patch+json` |
| Request/response DTOs | [`dto/`](src/main/java/com/example/crudreference/dto) | Java records |
| Paging & sorting from the URL | `@PageableDefault Pageable` + `spring.data.web.pageable.max-page-size` | `?page=0&size=20&sort=price,desc` |
| `@ControllerAdvice` + `ProblemDetail` (RFC 9457 / 7807) | [`GlobalExceptionHandler`](src/main/java/com/example/crudreference/exception/GlobalExceptionHandler.java) | extends `ResponseEntityExceptionHandler` |
| Content negotiation (JSON / XML) | [`WebConfig`](src/main/java/com/example/crudreference/config/WebConfig.java) + `jackson-dataformat-xml` | `Accept: application/xml`; unsupported → 406 |
| Servlet filters | `CorrelationIdFilter`, `SecurityHeadersFilter` | `OncePerRequestFilter` |
| OpenAPI / Swagger UI | [`OpenApiConfig`](src/main/java/com/example/crudreference/config/OpenApiConfig.java), `@Operation`, `@Tag`, `@Schema`, `@ParameterObject` | springdoc |

### Spring Data JPA

| Feature | Where |
|---------|-------|
| `@Entity`, `@Table`, `@Id`, `@GeneratedValue(IDENTITY)`, `@Column` | [`Category`](src/main/java/com/example/crudreference/entity/Category.java), [`Product`](src/main/java/com/example/crudreference/entity/Product.java) |
| `@ManyToOne(fetch = LAZY)` + `@JoinColumn` (owning side) | `Product.category` |
| `@OneToMany(mappedBy = …)` (inverse side) | `Category.products` |
| `@Enumerated(EnumType.STRING)` | `Product.status` |
| `@MappedSuperclass` | [`AuditableEntity`](src/main/java/com/example/crudreference/entity/AuditableEntity.java) |
| Auditing: `@CreatedDate`, `@LastModifiedDate`, `@CreatedBy`, `@LastModifiedBy`, `@EnableJpaAuditing`, `AuditorAware` | `AuditableEntity`, [`JpaConfig`](src/main/java/com/example/crudreference/config/JpaConfig.java) |
| `@Version` optimistic locking | `AuditableEntity.version` → 409 on concurrent update |
| `JpaRepository` | [`CategoryRepository`](src/main/java/com/example/crudreference/repository/CategoryRepository.java), [`ProductRepository`](src/main/java/com/example/crudreference/repository/ProductRepository.java) |
| Derived queries | `findBySku`, `existsBySku`, `existsBySkuAndIdNot`, `countByCategoryId`, `findByNameIgnoreCase` |
| `@Query` JPQL (named params, `join fetch`, `countQuery`) | `ProductRepository.findLowStock` |
| `@Query(nativeQuery = true)` | `CategoryRepository.fetchCategoryStats` |
| Interface projections | [`ProductSummaryView`](src/main/java/com/example/crudreference/repository/ProductSummaryView.java) (derived query), [`CategoryStatsView`](src/main/java/com/example/crudreference/repository/CategoryStatsView.java) (native query) |
| `Specification` + `JpaSpecificationExecutor` | [`ProductSpecifications`](src/main/java/com/example/crudreference/repository/ProductSpecifications.java), `ProductService.search` |
| `@EntityGraph` (avoid N+1) | `ProductRepository.findAll(Specification, Pageable)`, `findBySku` |
| `Pageable` / `Sort` / `Page` | services and controllers; [`PageResponse`](src/main/java/com/example/crudreference/dto/PageResponse.java) gives a stable JSON shape |
| `@Transactional` (`readOnly` at class level, read-write on writes) | [`ProductService`](src/main/java/com/example/crudreference/service/ProductService.java), [`CategoryService`](src/main/java/com/example/crudreference/service/CategoryService.java) |
| Flyway migrations, one DDL per vendor | [`db/migration`](src/main/resources/db/migration), `spring.flyway.locations` with `{vendor}` |
| `ddl-auto=validate`, `open-in-view=false` | [`application.yml`](src/main/resources/application.yml) |

### Bean Validation

| Feature | Where |
|---------|-------|
| `@Valid` on `@RequestBody` (Default group) | `CategoryController.create/update` |
| `@Validated(Group.class)` on `@RequestBody` | `ProductController.create` (`OnCreate`), `replace` (`OnUpdate`), `patch` (`OnPatch`) |
| Validation groups | [`ValidationGroups`](src/main/java/com/example/crudreference/validation/ValidationGroups.java), [`ProductRequest`](src/main/java/com/example/crudreference/dto/ProductRequest.java) |
| Built-in constraints | `@NotBlank @NotNull @Size @DecimalMin @DecimalMax @Digits @Positive @PositiveOrZero @Min @Max` |
| Custom constraint + `ConstraintValidator` | [`@Sku`](src/main/java/com/example/crudreference/validation/Sku.java), [`SkuValidator`](src/main/java/com/example/crudreference/validation/SkuValidator.java) |
| Constraints on `@PathVariable` / `@RequestParam` (built-in method validation) | `getById`, `getBySku`, `search`, `lowStock` |
| Clean 400 responses with an `errors` list | `GlobalExceptionHandler.handleMethodArgumentNotValid` / `handleHandlerMethodValidationException` |

### Testing

| Kind | Where |
|------|-------|
| Unit tests, JUnit 5 + Mockito (`@Mock`, `@Spy`, `@InjectMocks`, `ArgumentCaptor`, `@Nested`) | [`ProductServiceTest`](src/test/java/com/example/crudreference/service/ProductServiceTest.java), [`CategoryServiceTest`](src/test/java/com/example/crudreference/service/CategoryServiceTest.java) |
| Web slice: `@WebMvcTest` + `@MockitoBean` + MockMvc | [`ProductControllerTest`](src/test/java/com/example/crudreference/controller/ProductControllerTest.java), [`CategoryControllerTest`](src/test/java/com/example/crudreference/controller/CategoryControllerTest.java) |
| Repository slice: `@DataJpaTest` + `TestEntityManager` | [`ProductRepositoryTest`](src/test/java/com/example/crudreference/repository/ProductRepositoryTest.java), [`CategoryRepositoryTest`](src/test/java/com/example/crudreference/repository/CategoryRepositoryTest.java) |
| Parameterized tests | [`ETagsTest`](src/test/java/com/example/crudreference/controller/ETagsTest.java), [`ProductRequestValidationTest`](src/test/java/com/example/crudreference/validation/ProductRequestValidationTest.java) |
| Full integration: `@SpringBootTest` + `@AutoConfigureMockMvc` | [`CrudApiIntegrationTest`](src/test/java/com/example/crudreference/integration/CrudApiIntegrationTest.java) |

---

## API reference

Base path: `/api/v1`. All endpoints produce `application/json` (default) or `application/xml`.

| Method | Path | Success | Notes |
|--------|------|---------|-------|
| POST | `/categories` | 201 | `Location`, `ETag`; 409 if the name exists |
| GET | `/categories` | 200 | `?page&size&sort`, `X-Total-Count` |
| GET | `/categories/{id}` | 200 / 304 | `ETag`, `If-None-Match` |
| GET | `/categories/{id}/products` | 200 | nested resource, paged |
| GET | `/categories/stats` | 200 | native SQL aggregate |
| PUT | `/categories/{id}` | 200 | optional `If-Match` (412 if stale) |
| DELETE | `/categories/{id}` | 204 | 409 while it has products |
| POST | `/products` | 201 | `Location`, `ETag`; 409 duplicate SKU; 422 unknown `categoryId` |
| GET | `/products` | 200 | filters `name, categoryId, status, minPrice, maxPrice` + paging/sorting |
| GET | `/products/{id}` | 200 / 304 | `ETag`, `If-None-Match`, `Cache-Control: no-cache, private` |
| GET | `/products/sku/{sku}` | 200 | `@Sku` validated path variable |
| GET | `/products/summaries` | 200 | projection, `?status=ACTIVE`, `Cache-Control: max-age=30` |
| GET | `/products/low-stock` | 200 | JPQL, `?threshold=10` (0–1000) |
| PUT | `/products/{id}` | 200 | all fields required (incl. `status`); optional `If-Match` |
| PATCH | `/products/{id}` | 200 | only sent fields change; `application/json` or `application/merge-patch+json` |
| DELETE | `/products/{id}` | 204 | optional `If-Match` |

Sortable product fields: `id, sku, name, price, stock, status, createdAt, updatedAt`. Page size is capped at 100.

---

## curl examples

On Windows, run these in Git Bash or WSL; PowerShell's `curl` is a different command (use `curl.exe` there,
and mind the quoting).

```bash
# Create a category -> 201 Created, Location: /api/v1/categories/4, ETag: "0"
curl -i -X POST http://localhost:8080/api/v1/categories \
     -H 'Content-Type: application/json' \
     -d '{"name":"Garden","description":"Tools and plants"}'

# Create a product in it
curl -i -X POST http://localhost:8080/api/v1/products \
     -H 'Content-Type: application/json' \
     -d '{"sku":"GAR-1001","name":"Rake","price":15.00,"stock":4,"categoryId":4}'

# Read it; note the ETag
curl -i http://localhost:8080/api/v1/products/7

# Conditional GET -> 304 Not Modified while the version is unchanged
curl -i -H 'If-None-Match: "0"' http://localhost:8080/api/v1/products/7

# Same resource as XML (content negotiation)
curl -H 'Accept: application/xml' http://localhost:8080/api/v1/products/7

# Search: name contains "e", price 10–50, highest price first, page 0 of size 5
curl 'http://localhost:8080/api/v1/products?name=e&minPrice=10&maxPrice=50&sort=price,desc&page=0&size=5'

# Partial update (PATCH) with optimistic locking
curl -i -X PATCH http://localhost:8080/api/v1/products/7 \
     -H 'If-Match: "0"' -H 'Content-Type: application/merge-patch+json' \
     -d '{"stock": 9}'

# Full replacement (PUT); reusing the old ETag "0" now fails with 412 Precondition Failed
curl -i -X PUT http://localhost:8080/api/v1/products/7 \
     -H 'If-Match: "0"' -H 'Content-Type: application/json' \
     -d '{"sku":"GAR-1001","name":"Steel Rake","price":18.00,"stock":9,"status":"ACTIVE","categoryId":4}'

# Projection, JPQL and native-query endpoints
curl 'http://localhost:8080/api/v1/products/summaries?status=ACTIVE'
curl 'http://localhost:8080/api/v1/products/low-stock?threshold=10'
curl  http://localhost:8080/api/v1/categories/stats

# Delete
curl -i -X DELETE http://localhost:8080/api/v1/products/7 -H 'If-Match: "1"'

# Trace a request through the logs with your own correlation id
curl -i -H 'X-Correlation-Id: demo-123' http://localhost:8080/api/v1/products/1
```

---

## Error responses

Every error is an RFC 9457 problem document (`Content-Type: application/problem+json`, or `problem+xml`):

```json
{
  "type": "urn:problem-type:validation-error",
  "title": "Validation failed",
  "status": 400,
  "detail": "The request contains 2 invalid value(s).",
  "instance": "/api/v1/products",
  "timestamp": "2026-12-09T17:37:08.764Z",
  "correlationId": "fbf6bcef-d264-49c1-b04b-e31811652795",
  "errors": [
    { "field": "price", "message": "must not be null" },
    { "field": "sku",   "message": "must look like ABC-1234 (3 upper-case letters, a dash, 4 to 8 digits)" }
  ]
}
```

| Status | `type` | When |
|--------|--------|------|
| 400 | `validation-error` | Bean Validation failed (body, path variable or query parameter) |
| 400 | `invalid-sort` | `?sort=` names an unknown property |
| 400 | `about:blank` | malformed JSON, wrong parameter type |
| 404 | `not-found` | unknown id |
| 405 / 406 / 415 | `about:blank` | wrong method, unsupported `Accept`, unsupported `Content-Type` |
| 409 | `conflict` | duplicate SKU/name, category still in use |
| 409 | `concurrent-modification` | `@Version` detected a concurrent update |
| 409 | `data-integrity` | a database constraint rejected the change |
| 412 | `precondition-failed` | `If-Match` does not match the current `ETag` |
| 422 | `invalid-reference` | `categoryId` in the body does not exist |
| 500 | `internal-error` | anything unexpected; details are logged server-side only |

Stack traces, SQL and exception messages from libraries are **never** sent to the client
(`server.error.include-stacktrace=never` plus the explicit handlers). Quote the `correlationId` to find
the matching server log lines.

---

## Running against PostgreSQL or MySQL

Credentials are **never** stored in the repository: the profiles read them from environment variables.

| Variable | Meaning | Default |
|----------|---------|---------|
| `DB_URL` | JDBC URL | see the profile file |
| `DB_USERNAME` | database user | `testuser` |
| `DB_PASSWORD` | database password | *(none, required)* |

**PostgreSQL** ([`application-postgres.yml`](src/main/resources/application-postgres.yml)): tables go into
their own schema, `crud_reference`, which Flyway creates.

```bash
export DB_PASSWORD='<your password>'          # PowerShell: $env:DB_PASSWORD='<your password>'
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

**MySQL** ([`application-mysql.yml`](src/main/resources/application-mysql.yml)): the MySQL driver is
GPL-2.0 with the Universal FOSS Exception, so it sits behind an opt-in Maven profile.

```bash
export DB_PASSWORD='<your password>'
mvn -Pmysql spring-boot:run -Dspring-boot.run.profiles=mysql
```

Flyway picks the matching DDL from `db/migration/{vendor}` and then applies the shared seed data.

---

## Tests and coverage

```bash
mvn verify
```

This runs about 110 tests (unit, web slice, JPA slice and full integration), writes the coverage report
to `target/site/jacoco/index.html`, and **fails the build if line coverage is below 80 %**
(`jacoco.minimum.line.coverage` in [`pom.xml`](pom.xml)). Current coverage is about 98 % of lines and
92 % of branches.

Useful variations:

```bash
mvn test -Dtest=ProductControllerTest          # one class
mvn verify -Djacoco.minimum.line.coverage=0.90 # stricter gate
```

---

## Load testing with JMeter

The plan [`jmeter/crud-api-test-plan.jmx`](jmeter/crud-api-test-plan.jmx) runs the whole CRUD flow
(15 requests, including the 304, 400 and 412 negative paths) for each virtual user:

```bash
mvn spring-boot:run                                   # terminal 1
jmeter -n -t jmeter/crud-api-test-plan.jmx \
       -Jthreads=20 -Jloops=50 \
       -l jmeter/results/results.jtl -e -o jmeter/report   # terminal 2
```

See [`jmeter/README.md`](jmeter/README.md) for every property and how to read the HTML report.

---

## Code quality and security scans

The code is written to pass SonarQube and Checkmarx-style SAST rules:

* **No hard-coded secrets.** Passwords come from environment variables, and the H2 console is disabled.
* **Input validation** on every body, path variable and query parameter. Page size is capped and unknown
  sort properties are rejected.
* **No SQL built by string concatenation.** Queries use derived queries, `@Query` with bind parameters, or
  the Criteria API (`Specification`). `LIKE` wildcards in user input are escaped.
* **Safe logging.** Only ids are logged, client-supplied correlation ids are checked against a whitelist
  pattern, and [`LogSanitizer`](src/main/java/com/example/crudreference/util/LogSanitizer.java) is available
  for any other untrusted value.
* **No information leakage.** No stack traces or SQL errors reach clients, and every 500 is generic.
* **Defensive headers.** `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, CSP on `/api/**`.
* **No mass assignment.** Clients can only send the fields declared in the request DTOs.
* **Concurrency safety.** `@Version` together with `If-Match`.

Optional scans, kept out of the normal build because they are slow:

```bash
# SpotBugs + FindSecBugs (SAST)
mvn -Psecurity verify
# OWASP Dependency-Check (SCA); passing your own free NVD API key (property nvdApiKey) speeds it up
mvn -Psecurity org.owasp:dependency-check-maven:check
# SonarQube (needs a server, e.g. http://localhost:9000, and a token in SONAR_TOKEN)
mvn -Psecurity verify sonar:sonar -Dsonar.token=$SONAR_TOKEN
# Secrets and filesystem scans, if you have the tools
gitleaks detect --source .
trivy fs --scanners vuln,secret,misconfig .
```

---

## FOSS license compliance

* This project is licensed under the **Apache License 2.0** ([LICENSE](LICENSE), [NOTICE](NOTICE)).
* Every runtime dependency is open source. The full list with licenses is in
  [THIRD-PARTY-NOTICES.txt](THIRD-PARTY-NOTICES.txt), generated by `license-maven-plugin`. `mvn verify`
  regenerates it in `target/generated-sources/license/THIRD-PARTY.txt`. After changing dependencies,
  refresh the committed copy with:

  ```bash
  mvn license:add-third-party -Dlicense.outputDirectory=. -Dlicense.thirdPartyFilename=THIRD-PARTY-NOTICES.txt \
      -Dlicense.excludedScopes=test,provided,system -Dlicense.sortArtifactByName=true
  ```
* License mix today: mostly Apache-2.0, plus MIT, BSD, EPL-2.0/EDL-1.0 (Jakarta EE APIs), MPL-2.0/EPL-1.0
  (H2) and LGPL-2.1 (Hibernate ORM, used unmodified as a library). None of these require this project's
  own code to be relicensed.
* The MySQL driver (GPL-2.0 with the Universal FOSS Exception) is only added with `-Pmysql`.

---

## Suggested learning path

1. **Entities**: `AuditableEntity` → `Category` → `Product`, then the SQL in `db/migration`.
2. **Repositories**: derived queries → `@Query` → projections → `ProductSpecifications`.
3. **Service**: `ProductService`, focusing on `@Transactional`, `saveAndFlush`, and how `If-Match` and
   `@Version` work together.
4. **DTOs and validation**: `ProductRequest`, `ValidationGroups`, `@Sku`.
5. **Controller**: `ProductController`, one method per HTTP verb, and what each returns.
6. **Errors**: `GlobalExceptionHandler`. Call the API with bad input and compare the responses.
7. **Tests**: `ProductServiceTest` (Mockito) → `ProductControllerTest` (`@WebMvcTest`) →
   `ProductRepositoryTest` (`@DataJpaTest`) → `CrudApiIntegrationTest`.
8. Open Swagger UI and try everything; then run the JMeter plan.

Exercises: add a `Supplier` entity with a many-to-many to `Product`; add a `@Modifying` bulk-update query;
replace the hand-written mappers with MapStruct; add Spring Security and feed the user name into `AuditorAware`.

---

## License

Copyright 2026 Debajyoti Nath. Licensed under the [Apache License, Version 2.0](LICENSE).
