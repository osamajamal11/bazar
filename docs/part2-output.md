# Lab 2 observed output and measurements

## Frontend root endpoint

After a browser request to `http://localhost:8083/` returned Spring's 404 fallback page, the frontend root was given a JSON API index. The frontend image rebuilt successfully (`mvn -B clean verify` inside Docker), and the recreated container returned:

```json
{"service":"Bazar frontend","endpoints":["GET /search/{topic}","GET /info/{id}","POST /purchase/{id}","PUT /update/{id}"]}
```

## User-run deployment on the default stack

The user supplied actual PowerShell output from `docker compose up --build -d`, `docker compose ps`, frontend requests, `python tests/part2.py`, and service logs on 2026-12-12. Compose reported five running services, with frontend on host port 8083. The build output showed cached Maven verification layers; it does not show tests being rerun during this invocation. The frontend returned all three new titles for `/search/new%20arrivals`, and `/info/5` returned quantity 10 and price 40 before the test.

```text
PASS: three new titles, cache invalidation on update and purchase
Update including invalidation and replication: 56.432 ms
First lookup after invalidation (cache miss): 13.060 ms
| Request | Mean ms | Stdev ms |
|---|---:|---:|
| Info cached | 15.254 | 7.272 |
| Info bypass cache | 19.595 | 7.569 |
| Search | 17.615 | 6.702 |
| Purchase | 63.593 | 15.065 |
PASS: final stock 13 after six purchases
```

These timings are from the user's default-stack run. Cached info was 4.341 ms (22.2%) faster than cache bypass in this sample. The supplied order logs contained six `bought book How to finish Project 3 on time` lines. This test modified book 5 in the default stack: final quantity 13 and price 42. The default-stack replica databases were not compared in the supplied output.

## Full representative request sequence from the isolated stack

These are additional actual frontend responses captured on host port 8084. They use book 6 so the earlier book 5 latency results stay distinguishable. The update and purchase changed book 6 in the isolated database; no default-stack data was changed by this sequence.

```text
GET /search/new%20arrivals -> 200 [{"id":5,"title":"How to finish Project 3 on time"},{"id":6,"title":"Why theory classes are so hard."},{"id":7,"title":"Spring in the Pioneer Valley"}]
GET /info/6 -> 200 {"title":"Why theory classes are so hard.","quantity":10,"price":40.0}
GET /info/999999 -> 404 {"error":"Book not found: Book not found: 999999"}
PUT /update/6 {"quantity":3,"price":42} -> 200 {"title":"Why theory classes are so hard.","quantity":3,"price":42.0}
GET /info/6 -> 200 {"title":"Why theory classes are so hard.","quantity":3,"price":42.0}
POST /purchase/6 -> 200 {"message":"bought book Why theory classes are so hard."}
GET /info/6 -> 200 {"title":"Why theory classes are so hard.","quantity":2,"price":42.0}
POST /purchase/999999 -> 404 {"error":"Book not found: Book not found: 999999"}
PUT /update/6 {"quantity":0} -> 200 {"title":"Why theory classes are so hard.","quantity":0,"price":42.0}
POST /purchase/6 -> 409 {"error":"Item out of stock"}
GET /info/6 -> 200 {"title":"Why theory classes are so hard.","quantity":0,"price":42.0}
```

The order-primary log captured during this sequence included:

```text
order-1  | 2026-12-12T18:30:13.206Z  INFO 1 --- [           main] o.s.boot.tomcat.TomcatWebServer          : Tomcat started on port 8082 (http) with context path '/'
order-1  | bought book Why theory classes are so hard.
```

These logs demonstrate that the successful purchase printed the required message in the order component. The frontend responses demonstrate that subsequent reads observed the update and decrement. The missing-book response contains a duplicated phrase inherited from the Part 1 exception text; its HTTP status is 404.

## Agent-run isolated deployment

Executed on 2026-12-12 in an isolated Docker Compose project named `bazar-lab2`, with frontend published on host port 8084 and separate named SQLite volumes. The five Java images built successfully; each Dockerfile ran `mvn -B clean verify`. `docker compose config --quiet` passed. Compose reported five running services: catalog, catalog2, order, order2, frontend.

```text
PASS: three new titles, cache invalidation on update and purchase
Update including invalidation and replication: 105.879 ms
First lookup after invalidation (cache miss): 13.171 ms
| Request | Mean ms | Stdev ms |
|---|---:|---:|
| Info cached | 8.617 | 4.546 |
| Info bypass cache | 13.361 | 3.784 |
| Search | 12.556 | 3.298 |
| Purchase | 98.201 | 21.580 |
PASS: final stock 13 after six purchases
```

The table contains 50 sequential samples each for info and search, and five for purchase. The first purchase was used for consistency assertions before the five timing samples. On this run, cached info was 4.744 ms faster on average, approximately 35.5% below the cache-bypass mean. This is one short local run, not a stable throughput estimate. The update time includes both invalidation and database replication, so it does not isolate the invalidation RPC cost. The next lookup after that update was a cache miss at 13.171 ms. An earlier run yielded cached info 12.407 ± 5.810 ms, bypassed info 22.127 ± 7.303 ms, search 30.553 ± 11.944 ms, and purchase 362.337 ± 133.388 ms, showing substantial startup/runtime variability.

After the first run, copies of primary and follower SQLite files were queried. The `books` tables had seven rows and matched exactly; the `orders` tables had six rows and matched exactly. The test was rerun for the added timing fields, resetting the new book's inventory and producing six additional test orders. The isolated five-container stack was then restarted. A subsequent frontend GET returned:

```json
{"title":"How to finish Project 3 on time","quantity":13,"price":42.0}
```

The restart result confirms retained stock and price. The replica row comparison was performed before the rerun and restart; a second row comparison after restart was not performed. Relevant restart logs showed catalog and catalog2 listening on port 8081, order and order2 on 8082, and frontend on 8083 inside its container.

The info comparison is plotted in [part2-latency.svg](part2-latency.svg). These results do not establish high availability or recovery from a failed primary; the implementation requires primaries for writes.
