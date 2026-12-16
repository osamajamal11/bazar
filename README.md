# Bazar

Bazar is a Java 17 / Spring Boot bookstore API with catalog, order, and frontend services. Catalog and order data are stored in SQLite. Docker Compose starts five containers: one frontend, two catalog instances, and two order instances, with a separate database volume for each backend.

## Quick start

Install Docker Desktop with Linux containers enabled (or Docker Engine on Linux) and Docker Compose v2. Port 8083 must be available. Docker builds the Java services, so a host Java or Maven installation is not required. The first build needs access to Docker Hub and Maven Central.

Run from the repository root:

```sh
docker compose config --quiet
docker compose up --build -d
docker compose ps
docker compose logs --tail=100
```

Startup is asynchronous. Check the API with `GET /info/1` and retry until it returns HTTP 200; a running container does not necessarily mean the application is ready.

PowerShell:

```powershell
Invoke-RestMethod http://localhost:8083/info/1
```

Bash:

```sh
curl http://localhost:8083/info/1
```

## API

Only the frontend publishes a host port. The default base URL is `http://localhost:8083`; catalog and order listen internally on ports 8081 and 8082.

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/search/{topic}` | Find book IDs and titles for a topic. |
| GET | `/info/{id}` | Read a book's title, quantity, and price. |
| PUT | `/update/{id}` | Replace supplied inventory quantity and/or price. |
| POST | `/purchase/{id}` | Attempt to buy one copy. |

Use IDs returned by search, especially with an existing database. Updates set absolute values: `quantity: 10` means ten copies available, not ten additional copies. Purchases change inventory and create orders.

For example, in PowerShell, after choosing a book ID:

```powershell
$bookId = 1
$body = @{ quantity = 10; price = 40 } | ConvertTo-Json
Invoke-RestMethod -Method Put -Uri "http://localhost:8083/update/$bookId" -ContentType 'application/json' -Body $body
Invoke-RestMethod -Method Post -Uri "http://localhost:8083/purchase/$bookId"
Invoke-RestMethod -Uri "http://localhost:8083/info/$bookId"
```

Missing books return 404; exhausted stock returns 409; invalid negative updates return 400. Upstream availability failures can return 503. A failed or timed-out purchase may already have changed inventory, so inspect logs and data before retrying it.

## Current implementation notes

The Part 1 and Part 2 documents record different stages of the project. The current Compose file defines the replicated deployment, but the current frontend forwards requests to the singular `CATALOG_BASE_URL` and `ORDER_BASE_URL` settings. It does not currently use the plural URL settings for round robin routing, connect its info path to the cache, implement `?cache=false`, or expose `GET /`.

Consequently, `tests/part2.py` currently fails its initial home-route check, and its cached-versus-uncached timing comparison cannot validate caching in this frontend. Treat the Part 2 design and recorded results as historical documentation rather than a guarantee of current behavior.

Search topics containing spaces also need verification: the frontend currently encodes a URL string before passing it to `RestTemplate`, which can encode it again. Do not assume the existing search examples or integration test pass until this is checked.

## Tests

Python 3 is required for the host integration scripts; they use the standard library. Both scripts modify inventory and place real orders in the selected deployment. Use disposable test data.

For the Part 1 integration test, stop any other deployment occupying port 8083, then run:

```sh
docker compose -p bazar-test up --build -d
python tests/integration.py
docker compose -p bazar-test logs --tail=100
docker compose -p bazar-test down
```

The script uses port 8083 directly. It sets book 1 to seven copies at price 12.5, sends 24 concurrent purchases, and expects seven successes, 17 conflicts, and final stock zero. See the current implementation notes above for the search limitation.

The Part 2 script accepts the `BAZAR_URL` environment variable and tests the three new titles, inventory updates, purchases, and request timings. See [the Part 2 run guide](docs/part2-run.md) for details and current limitations.

## Data and lifecycle

```sh
docker compose restart
docker compose down
```

Named volumes survive restart, rebuild, and `down`. `docker compose down -v` removes the deployment's volumes and their database contents. Existing database files in this checkout are not automatically imported into those volumes. Back up databases before migrations or destructive cleanup.

To use another host port in PowerShell, set `$env:FRONTEND_PORT = '8084'` before starting Compose. In Bash, use `FRONTEND_PORT=8084 docker compose up --build -d`. Use the selected port in subsequent API calls.

## Troubleshooting

| Symptom | Check |
| --- | --- |
| Docker cannot connect to its engine | Start Docker Desktop and select Linux containers. |
| Port 8083 is occupied | Stop the conflicting deployment or set `FRONTEND_PORT`. |
| Requests fail just after startup | Inspect `docker compose logs --tail=100` and retry an info request. |
| Followers repeatedly restart | Inspect `docker compose logs catalog2 order2` and primary readiness. |
| Build cannot download dependencies | Check connectivity and proxy settings for Docker Hub and Maven Central. |
| SQLite writes fail | Check volume permissions and disk space; do not delete databases as a repair step. |

## Further reading

- [Part 1 run and concurrency guide](docs/run.md)
- [Part 1 architecture and failure boundaries](docs/design.md)
- [Part 1 recorded results](docs/output.md)
- [Part 2 run and evaluation guide](docs/part2-run.md)
- [Part 2 replication and caching design](docs/part2-design.md)
- [Part 2 recorded results](docs/part2-output.md)

This is a trusted-lab deployment: maintenance and internal replication endpoints are unauthenticated, and purchases are not atomic transactions across services. See the design documents for failure and recovery limitations.
