# Actual execution evidence
This file reports observed results, not example successes.

- Repository inspection: initial git status was clean.
- Compared seed SQL with the extracted Lab1-v3.pdf text: four titles and two topics match.
- `docker compose config --quiet`: completed successfully with no output.
- `docker version`: client 29.9.3, context desktop-linux; engine connection failed:
```text
permission denied while trying to connect to the docker API at npipe:////./pipe/dockerDesktopLinuxEngine
```
- Initial Maven wrapper test attempt failed because the default wrapper cache was not writable.
- Retried with MAVEN_USER_HOME under the writable workspace:
```text
The remote name could not be resolved: 'repo.maven.apache.org'
Cannot start maven from wrapper
```

The initial agent environment could not run Docker. Subsequent user-provided terminal output confirms all three images built, including each Dockerfile's mvn -B clean verify step, and all three containers started. The user then ran the integration test successfully. Subsequent user-provided restart and database inspection results verify persistence. User-executed outage checks also confirm 503 propagation for both unavailable backends and successful catalog recovery.

## User-executed service-outage evidence
The user supplied the following results on 2026-11-15. Times below are the HTTP Date headers in GMT.

```text
docker compose stop catalog
Container bazar-catalog-1 Stopped

GET http://localhost:8083/info/1
HTTP/1.1 503
Date: Sun, 15 Nov 2026 00:18:59 GMT
{"error":"Upstream service unavailable; purchase outcome may be unknown"}

POST http://localhost:8083/purchase/1
HTTP/1.1 503
Date: Sun, 15 Nov 2026 00:19:21 GMT
{"error":"Upstream service unavailable; purchase outcome may be unknown"}

docker compose start catalog
Container bazar-catalog-1 Started

GET http://localhost:8083/info/1
HTTP/1.1 200
Date: Sun, 15 Nov 2026 00:19:44 GMT
{"title":"How to get a good grade in DOS in 40 minutes a day.","quantity":0,"price":12.5}

docker compose stop order
Container bazar-order-1 Stopped

POST http://localhost:8083/purchase/1
HTTP/1.1 503
Date: Sun, 15 Nov 2026 00:20:09 GMT
{"error":"Upstream service unavailable; purchase outcome may be unknown"}

docker compose start order
Container bazar-order-1 Started
```

Both backend outages propagated as 503 through the frontend. Catalog recovery returned 200 with retained inventory and price. The user subsequently verified order recovery with this actual response:

```text
POST http://localhost:8083/purchase/1
HTTP/1.1 409
Content-Type: application/json
Content-Length: 29
Date: Sun, 15 Nov 2026 00:22:47 GMT

{"error":"Item out of stock"}
```

This confirms the restarted order service communicates with catalog and propagates the exhausted-stock response through the frontend.

## User-executed restart persistence evidence
The user supplied docker compose restart output showing all three containers restarting, followed by a successful GET and a copy of the persisted order database.

```text
GET http://localhost:8083/info/1
{"title":"How to get a good grade in DOS in 40 minutes a day.","quantity":0,"price":12.5}
docker compose cp order:/data/orders.db ./orders-test.db
bazar-order-1 Copied bazar-order-1:/data/orders.db to ./orders-test.db
```

SELECT * FROM orders on the copied SQLite database returned seven rows with IDs 1 through 7, all for book_id 1 and the DOS grade book title. Their purchased_at values were:

```text
1 2026-11-15T00:10:22.333977418Z
2 2026-11-15T00:10:22.335529768Z
3 2026-11-15T00:10:22.331027361Z
4 2026-11-15T00:10:22.337262002Z
5 2026-11-15T00:10:22.330934393Z
6 2026-11-15T00:10:22.326900063Z
7 2026-11-15T00:10:22.333906696Z
```

These results confirm retained stock, price, and order rows after restart. The local database snapshot is excluded from Git.

Additional checks:
- After network permission was granted, the wrapper command exited with code 0 but emitted no Maven build/test output. This is not accepted as evidence of a successful build.
- docker compose config --services printed exactly catalog, order, frontend.
- Python AST parsing printed Integration test syntax OK (syntax validation only).
- git diff --check reported no whitespace errors; Git emitted line-ending conversion warnings for two Java files.

## User-executed integration evidence
The following is actual terminal output supplied by the user, not execution inside the agent environment. It verifies search, all four books, info, updates, missing-book and out-of-stock responses, concurrent purchases, and purchase log messages.
```text
PS C:\Users\Osama\Desktop\bazar> docker compose ps
NAME               IMAGE            COMMAND                  SERVICE    CREATED         STATUS         PORTS
bazar-catalog-1    bazar-catalog    "java -jar /app/serv…"   catalog    2 minutes ago   Up 2 minutes
bazar-frontend-1   bazar-frontend   "java -jar /app/serv…"   frontend   2 minutes ago   Up 2 minutes   0.0.0.0:8083->8083/tcp, [::]:8083->8083/tcp
bazar-order-1      bazar-order      "java -jar /app/serv…"   order      2 minutes ago   Up 2 minutes
PS C:\Users\Osama\Desktop\bazar> python tests/integration.py
GET /info/1 (200, {'title': 'How to get a good grade in DOS in 40 minutes a day.', 'quantity': 10, 'price': 40.0})
GET /search/distributed%20systems (200, [{'id': 1, 'title': 'How to get a good grade in DOS in 40 minutes a day.'}, {'id': 2, 'title': 'RPCs for Noobs.'}])
GET /info/1 (200, {'title': 'How to get a good grade in DOS in 40 minutes a day.', 'quantity': 10, 'price': 40.0})
GET /info/2 (200, {'title': 'RPCs for Noobs.', 'quantity': 5, 'price': 50.0})
GET /search/undergraduate%20school (200, [{'id': 3, 'title': 'Xen and the Art of Surviving Undergraduate School.'}, {'id': 4, 'title': 'Cooking for the Impatient Undergrad.'}])
GET /info/3 (200, {'title': 'Xen and the Art of Surviving Undergraduate School.', 'quantity': 7, 'price': 45.0})
GET /info/4 (200, {'title': 'Cooking for the Impatient Undergrad.', 'quantity': 8, 'price': 35.0})
GET /info/999999 (404, {'error': 'Book not found: Book not found: 999999'})
POST /purchase/999999 (404, {'error': 'Book not found: Book not found: 999999'})
PUT /update/1 (400, {'error': 'Quantity and price must be nonnegative'})
PUT /update/1 (200, {'title': 'How to get a good grade in DOS in 40 minutes a day.', 'quantity': 7, 'price': 12.5})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (409, {'error': 'Item out of stock'})
POST /purchase/1 (200, {'message': 'bought book How to get a good grade in DOS in 40 minutes a day.'})
POST /purchase/1 (200, {'message': 'bought book How to get a good grade in DOS in 40 minutes a day.'})
POST /purchase/1 (200, {'message': 'bought book How to get a good grade in DOS in 40 minutes a day.'})
POST /purchase/1 (200, {'message': 'bought book How to get a good grade in DOS in 40 minutes a day.'})
POST /purchase/1 (200, {'message': 'bought book How to get a good grade in DOS in 40 minutes a day.'})
POST /purchase/1 (200, {'message': 'bought book How to get a good grade in DOS in 40 minutes a day.'})
POST /purchase/1 (200, {'message': 'bought book How to get a good grade in DOS in 40 minutes a day.'})
GET /info/1 (200, {'title': 'How to get a good grade in DOS in 40 minutes a day.', 'quantity': 0, 'price': 12.5})
POST /purchase/1 (409, {'error': 'Item out of stock'})
PASS: 24 simultaneous attempts, exactly 7 successes, final stock 0.
PS C:\Users\Osama\Desktop\bazar> docker compose logs --tail=30 order
order-1  |   .   ____          _            __ _ _
order-1  |  /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
order-1  | ( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
order-1  |  \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
order-1  |   '  |____| .__|_| |_|_| |_\__, | / / / /
order-1  |  =========|_|==============|___/=/_/_/_/
order-1  |
order-1  |  :: Spring Boot ::                (v4.0.6)
order-1  |
order-1  | 2026-11-15T00:07:26.978Z  INFO 1 --- [           main] dos.project.DosApplication               : Starting DosApplication v0.0.1-SNAPSHOT using Java 17.0.21 with PID 1 (/app/service.jar started by root in /app)
order-1  | 2026-11-15T00:07:27.056Z  INFO 1 --- [           main] dos.project.DosApplication               : No active profile set, falling back to 1 default profile: "default"
order-1  | 2026-11-15T00:07:34.121Z  INFO 1 --- [           main] o.s.boot.tomcat.TomcatWebServer          : Tomcat initialized with port 8082 (http)
order-1  | 2026-11-15T00:07:34.175Z  INFO 1 --- [           main] o.apache.catalina.core.StandardService   : Starting service [Tomcat]
order-1  | 2026-11-15T00:07:34.175Z  INFO 1 --- [           main] o.apache.catalina.core.StandardEngine    : Starting Servlet engine: [Apache Tomcat/11.0.21]
order-1  | 2026-11-15T00:07:34.395Z  INFO 1 --- [           main] b.w.c.s.WebApplicationContextInitializer : Root WebApplicationContext: initialization completed in 6973 ms
order-1  | 2026-11-15T00:07:35.743Z  INFO 1 --- [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-1 - Starting...
order-1  | 2026-11-15T00:07:36.719Z  INFO 1 --- [           main] com.zaxxer.hikari.pool.HikariPool        : HikariPool-1 - Added connection org.sqlite.jdbc4.JDBC4Connection@69d23296
order-1  | 2026-11-15T00:07:36.752Z  INFO 1 --- [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-1 - Start completed.
order-1  | 2026-11-15T00:07:40.512Z  INFO 1 --- [           main] o.s.boot.tomcat.TomcatWebServer          : Tomcat started on port 8082 (http) with context path '/'
order-1  | 2026-11-15T00:07:40.630Z  INFO 1 --- [           main] dos.project.DosApplication               : Started DosApplication in 16.872 seconds (process running for 21.41)
order-1  | 2026-11-15T00:10:20.194Z  INFO 1 --- [nio-8082-exec-1] o.a.c.c.C.[Tomcat].[localhost].[/]       : Initializing Spring DispatcherServlet 'dispatcherServlet'
order-1  | 2026-11-15T00:10:20.195Z  INFO 1 --- [nio-8082-exec-1] o.s.web.servlet.DispatcherServlet        : Initializing Servlet 'dispatcherServlet'
order-1  | 2026-11-15T00:10:20.201Z  INFO 1 --- [nio-8082-exec-1] o.s.web.servlet.DispatcherServlet        : Completed initialization in 5 ms
order-1  | bought book How to get a good grade in DOS in 40 minutes a day.
order-1  | bought book How to get a good grade in DOS in 40 minutes a day.
order-1  | bought book How to get a good grade in DOS in 40 minutes a day.
order-1  | bought book How to get a good grade in DOS in 40 minutes a day.
order-1  | bought book How to get a good grade in DOS in 40 minutes a day.
order-1  | bought book How to get a good grade in DOS in 40 minutes a day.
order-1  | bought book How to get a good grade in DOS in 40 minutes a day.
```
