# Lab 2 run and evaluation

> Current checkout: the frontend does not implement `GET /`, cache bypass, or round robin routing. `tests/part2.py` therefore fails its initial home-route check. The commands and measurements below describe the intended Part 2 workflow; see the [README](../README.md#current-implementation-notes) before evaluating this revision.

Prerequisites: Docker Desktop Linux engine and Compose v2, Python 3 for the host test, and free port 8083. From the repository root, back up the Part 1 volumes before upgrading. Existing primary volumes retain their database files; new follower volumes are initialized from primary snapshots at startup.

```powershell
docker compose up --build -d
docker compose ps
curl.exe http://localhost:8083/search/new%20arrivals
curl.exe http://localhost:8083/
curl.exe http://localhost:8083/info/5
python tests/part2.py
docker compose logs --tail=100
```

The test changes inventory and price of the new Project 3 book and issues six purchases. Use disposable volumes for a clean evaluation. To leave a Part 1 deployment on port 8083 untouched, set `FRONTEND_PORT=8084`, use `docker compose -p bazar-lab2 up --build -d`, set `BAZAR_URL=http://localhost:8084`, and run `python tests/part2.py`. Afterwards use `docker compose -p bazar-lab2 down`. Do not use `down -v` on volumes containing valuable data. For the isolated test, copy the printed timing table into docs/part2-output.md along with the actual console output and any relevant logs. Repeat timing runs to assess variability.

Cache consistency checks: request info to fill cache, update quantity/price through frontend, request info again; then purchase and request info again. `tests/part2.py` asserts these values. The query `?cache=false` measures uncached info. To compare replica files, copy both catalog SQLite databases while services are stopped and compare books rows with Python sqlite3. The order replicas can be checked similarly.

Troubleshooting: if followers restart repeatedly, inspect `docker compose logs catalog2 order2` and ensure primaries became ready. A failed replication or invalidation call can leave a partial write; inspect logs and database rows before retrying purchases. The system does not automatically retry ambiguous purchases.
