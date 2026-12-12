"""Run against disposable Compose volumes: this updates book 5."""
import json, os, statistics, time, urllib.request
BASE=os.environ.get("BAZAR_URL","http://localhost:8083")
def call(method,path,body=None):
    req=urllib.request.Request(BASE+path,method=method,data=json.dumps(body).encode() if body is not None else None,
                               headers={"Content-Type":"application/json"})
    start=time.perf_counter()
    with urllib.request.urlopen(req,timeout=30) as response:
        return (time.perf_counter()-start)*1000,json.load(response)
def mean(path,n=50):
    times=[call("GET",path)[0] for _ in range(n)]
    return statistics.mean(times),statistics.stdev(times)
_,home=call("GET","/")
assert home["service"]=="Bazar frontend"
for _ in range(60):
    try:
        _,books=call("GET","/search/new%20arrivals")
        assert len(books)==3
        break
    except Exception:
        time.sleep(1)
else: raise AssertionError("services did not become ready")
book_id=next(b["id"] for b in books if b["title"]=="How to finish Project 3 on time")
call("PUT",f"/update/{book_id}",{"quantity":20,"price":41})
_,first=call("GET",f"/info/{book_id}")
assert first["quantity"]==20
invalidation_ms,updated=call("PUT",f"/update/{book_id}",{"quantity":19,"price":42})
miss_ms,after=call("GET",f"/info/{book_id}")
assert after["quantity"]==19 and after["price"]==42
_,purchase=call("POST",f"/purchase/{book_id}")
assert purchase["message"]=="bought book How to finish Project 3 on time"
_,after_buy=call("GET",f"/info/{book_id}")
assert after_buy["quantity"]==18
print("PASS: three new titles, cache invalidation on update and purchase",flush=True)
print(f"Update including invalidation and replication: {invalidation_ms:.3f} ms",flush=True)
print(f"First lookup after invalidation (cache miss): {miss_ms:.3f} ms",flush=True)
print("| Request | Mean ms | Stdev ms |",flush=True)
print("|---|---:|---:|",flush=True)
for label,path in [("Info cached",f"/info/{book_id}"),("Info bypass cache",f"/info/{book_id}?cache=false"),
                   ("Search","/search/new%20arrivals")]:
    avg,sd=mean(path)
    print(f"| {label} | {avg:.3f} | {sd:.3f} |",flush=True)
purchase_times=[]
for _ in range(5):
    duration,_=call("POST",f"/purchase/{book_id}")
    purchase_times.append(duration)
print(f"| Purchase | {statistics.mean(purchase_times):.3f} | {statistics.stdev(purchase_times):.3f} |",flush=True)
_,final=call("GET",f"/info/{book_id}")
assert final["quantity"]==13
print("PASS: final stock 13 after six purchases",flush=True)
