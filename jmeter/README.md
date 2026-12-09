# JMeter load test

`crud-api-test-plan.jmx` runs the whole CRUD flow once per iteration and per virtual user:

| # | Request | Expected |
|---|---------|----------|
| 01 | `POST /api/v1/categories` (unique name) | 201, extracts `categoryId` |
| 02 | `POST /api/v1/products` (random SKU `JMT-########`) | 201, extracts `productId` and the `ETag` |
| 03 | `GET /api/v1/products/{id}` | 200 |
| 04 | `GET /api/v1/products/{id}` with `If-None-Match` | 304 |
| 05 | `GET /api/v1/products?name=&categoryId=&page=&size=&sort=` | 200 |
| 06 | `GET /api/v1/products/summaries` (projection) | 200 |
| 07 | `GET /api/v1/products/low-stock` (JPQL) | 200 |
| 08 | `GET /api/v1/categories/stats` (native SQL) | 200 |
| 09 | `GET /api/v1/categories/{id}/products` | 200 |
| 10 | `PATCH /api/v1/products/{id}` with `If-Match`, `application/merge-patch+json` | 200, new `ETag` |
| 11 | `PUT /api/v1/products/{id}` with `If-Match` | 200, new `ETag` |
| 12 | `PUT` with a stale `If-Match: "0"` | 412 (negative test) |
| 13 | `POST` an invalid product | 400 (negative test) |
| 14 | `DELETE /api/v1/products/{id}` with `If-Match` | 204 |
| 15 | `DELETE /api/v1/categories/{id}` | 204 |

Every request carries `X-Correlation-Id: jmeter-<thread>-<n>`, so a failing sample can be found in the
application log. Each response-code assertion uses "Ignore status", so expected 304/400/412 answers are
counted as successes.

## Install JMeter

Download Apache JMeter 5.6 or later (Apache-2.0) from https://jmeter.apache.org/download_jmeter.cgi,
unzip it, and add its `bin` folder to `PATH`. It needs Java 8+ (Java 17/21 is fine).

## Run

Start the application first (`mvn spring-boot:run`), then run JMeter in **non-GUI mode**, which is the
recommended way for real load:

```bash
jmeter -n -t jmeter/crud-api-test-plan.jmx -l jmeter/results/results.jtl -e -o jmeter/report
```

Open `jmeter/report/index.html` for the HTML dashboard (throughput, percentiles, errors).
`jmeter/results/` and `jmeter/report/` are git-ignored; JMeter refuses to write into a non-empty
report folder, so delete it between runs.

Properties (all optional, pass with `-J`):

| Property | Default | Meaning |
|----------|---------|---------|
| `host` | `localhost` | server host |
| `port` | `8080` | server port |
| `protocol` | `http` | `http` or `https` |
| `threads` | `10` | concurrent virtual users |
| `rampup` | `10` | seconds to start all users |
| `loops` | `20` | iterations per user |

Example: `jmeter -n -t jmeter/crud-api-test-plan.jmx -Jport=8090 -Jthreads=50 -Jloops=100 -l jmeter/results/r.jtl`

To edit the plan, open it in the GUI (`jmeter -t jmeter/crud-api-test-plan.jmx`) and add a
"View Results Tree" listener while debugging; remove listeners again before load runs.

Tip: with the default in-memory H2 database the numbers mostly measure the web and JPA layers. Run the
application with the `postgres` profile for more realistic figures.
