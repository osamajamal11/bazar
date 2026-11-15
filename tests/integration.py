"""Run only against a disposable test deployment: changes book 1 stock/price."""
import concurrent.futures, json, threading, urllib.request, urllib.error, time
BASE = "http://localhost:8083"
def request(method, path, body=None):
    req = urllib.request.Request(BASE+path, data=None if body is None else json.dumps(body).encode(),
                                 headers={"Content-Type":"application/json"}, method=method)
    try:
        with urllib.request.urlopen(req, timeout=40) as r: result = r.status, json.load(r)
    except urllib.error.HTTPError as e: result = e.code, json.load(e)
    print(method, path, result, flush=True)
    return result
for _ in range(60):
    try:
        if request("GET","/info/1")[0] == 200: break
    except OSError: pass
    time.sleep(1)
else: raise AssertionError("services did not become ready")
expected = {
 "distributed%20systems": ["How to get a good grade in DOS in 40 minutes a day.", "RPCs for Noobs."],
 "undergraduate%20school": ["Xen and the Art of Surviving Undergraduate School.", "Cooking for the Impatient Undergrad."]
}
for topic,titles in expected.items():
    status, books = request("GET","/search/"+topic)
    assert status == 200 and sorted(b["title"] for b in books) == sorted(titles)
    for book in books: assert request("GET","/info/"+str(book["id"]))[0] == 200
assert request("GET","/info/999999")[0] == 404
assert request("POST","/purchase/999999")[0] == 404
assert request("PUT","/update/1",{"quantity":-1})[0] == 400
N, attempts = 7, 24
assert request("PUT","/update/1",{"quantity":N,"price":12.5})[0] == 200
gate = threading.Barrier(attempts)
def buy(_):
    gate.wait()
    return request("POST","/purchase/1")
with concurrent.futures.ThreadPoolExecutor(max_workers=attempts) as pool:
    results = list(pool.map(buy, range(attempts)))
assert sum(status == 200 for status,_ in results) == N, results
assert all(status in (200,409) for status,_ in results)
assert all(body["message"].startswith("bought book ") for status,body in results if status == 200)
status, info = request("GET","/info/1")
assert status == 200 and info["quantity"] == 0 and info["price"] == 12.5
assert request("POST","/purchase/1")[0] == 409
print("PASS: 24 simultaneous attempts, exactly 7 successes, final stock 0.")
