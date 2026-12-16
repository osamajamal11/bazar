# Running Part 1

> For the current deployment overview, start with the [README](../README.md). This guide records the Part 1 workflow; the current Compose file also starts catalog and order followers. See the README's implementation notes for known search and Part 2 limitations.
Prerequisites: Docker Desktop with Linux containers (or Linux Docker Engine), Docker Compose v2, internet access to Docker Hub and Maven Central, and free host port 8083. Python 3 is needed only for the host integration test. No host Java or Maven installation is required for Docker builds.

From the repository root:
```sh
docker compose config --quiet
docker compose up --build -d
docker compose ps
docker compose logs --tail=100
curl http://localhost:8083/search/distributed%20systems
curl http://localhost:8083/info/1
curl -X PUT http://localhost:8083/update/1 -H "Content-Type: application/json" -d '{"quantity":10,"price":40}'
curl -X POST http://localhost:8083/purchase/1
docker compose restart
curl http://localhost:8083/info/1
docker compose down
```
In PowerShell use curl.exe and appropriate JSON quoting, or Invoke-RestMethod. Startup is asynchronous; retry GET /info/1 until HTTP 200. Dependencies may initially return 503 until ready. Restart policies restart exited services; clients must wait for readiness. No purchase retries are automatic.

Named catalog-data and order-data volumes survive restart, down, and rebuild. Never use down -v on valuable data. Existing host database files are not automatically imported into new Docker volumes. Stop all writers and back up databases before any manual migration.

## Integration and concurrency
Use an isolated project so the test does not change production inventory (stop any other deployment using port 8083 first):
```sh
docker compose -p bazar-test up --build -d
python tests/integration.py
docker compose -p bazar-test logs order
docker compose -p bazar-test restart
curl http://localhost:8083/info/1
docker compose -p bazar-test logs --tail=100
docker compose -p bazar-test down
```
The test sets book 1 stock to 7 and price to 12.5, sends 24 concurrent purchases using a barrier, requires exactly 7 successes and 17 conflicts, and checks final stock zero. After restart info must still show zero and 12.5. Do not rerun the test as a substitute for checking persistence: it resets test inventory.

To inspect persistent order rows without adding a fourth container:
```sh
docker compose -p bazar-test cp order:/data/orders.db ./orders-test.db
python -c "import sqlite3; print(sqlite3.connect('orders-test.db').execute('select * from orders').fetchall())"
```
Copy after requests finish; stop order first for a consistent offline snapshot if other clients exist. Fresh test volumes should contain seven rows, retained after restart. Existing test volumes accumulate orders across runs.

Failure propagation: stop catalog, then request info/purchase and expect 503; start catalog and wait for readiness. Stop order and purchase should return 503. Missing IDs return 404 and exhausted inventory 409. Invalid negative updates return 400.

## Troubleshooting
Engine permission denied: start Docker Desktop, select Linux containers, and run these commands from a terminal authorized to access its engine. Maven download DNS errors require working DNS/proxy access to repo.maven.apache.org. Image pull failures require Docker Hub connectivity. Port conflicts require stopping the other process or changing the host port mapping and test BASE. SQLite failures require writable volume directories and available disk space. Do not delete databases as a startup repair.
