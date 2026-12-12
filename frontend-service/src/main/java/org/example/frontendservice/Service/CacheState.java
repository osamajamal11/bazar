package org.example.frontendservice.Service;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;
@Component
public class CacheState {
 public final ConcurrentHashMap<Integer,Object> entries=new ConcurrentHashMap<>();
 public final ConcurrentHashMap<Integer,AtomicInteger> pending=new ConcurrentHashMap<>();
 public final ConcurrentHashMap<Integer,AtomicInteger> versions=new ConcurrentHashMap<>();
 public int version(int id){return versions.computeIfAbsent(id,k->new AtomicInteger()).get();}
 public void begin(int id){pending.computeIfAbsent(id,k->new AtomicInteger()).incrementAndGet();versions.computeIfAbsent(id,k->new AtomicInteger()).incrementAndGet();entries.remove(id);}
 public void end(int id){pending.computeIfAbsent(id,k->new AtomicInteger()).decrementAndGet();versions.computeIfAbsent(id,k->new AtomicInteger()).incrementAndGet();entries.remove(id);}
 public boolean available(int id){return pending.getOrDefault(id,new AtomicInteger()).get()==0;}
}
