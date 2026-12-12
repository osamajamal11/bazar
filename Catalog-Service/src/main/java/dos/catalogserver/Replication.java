package dos.catalogserver;
import dos.catalogserver.Model.BookInfoResult;
import dos.catalogserver.Model.UpdateRequest;
import dos.catalogserver.Service.CatalogService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import java.util.Map;
import java.util.List;
@RestController
public class Replication {
 private final JdbcTemplate db;
 private final CatalogService catalog;
 private final RestTemplate http = new RestTemplate();
 @Value("${replica.primary-url:}") String primary;
 @Value("${replica.peer-url:}") String peer;
 @Value("${frontend.base-url:}") String frontend;
 public Replication(JdbcTemplate db,CatalogService catalog){this.db=db;this.catalog=catalog;}
 public boolean follower(){return !primary.isBlank();}
 public BookInfoResult forwardUpdate(int id,UpdateRequest request){
  return http.exchange(primary+"/api/catalog/update/"+id,org.springframework.http.HttpMethod.PUT,new org.springframework.http.HttpEntity<>(request),BookInfoResult.class).getBody();
 }
 public ResponseEntity<?> forwardReserve(int id){
  return http.postForEntity(primary+"/api/catalog/reserve/"+id,null,Object.class);
 }
 public void begin(int id){if(!frontend.isBlank()) http.postForEntity(frontend+"/internal/cache/begin/"+id,null,Void.class);}
 public void end(int id){if(!frontend.isBlank()) http.postForEntity(frontend+"/internal/cache/end/"+id,null,Void.class);}
 public void replicate(int id){
  if(!peer.isBlank()) {
   var row=db.queryForMap("SELECT id,title,topic,quantity,price FROM books WHERE id=?",id);
   http.postForEntity(peer+"/internal/catalog/replicate",row,Void.class);
  }
 }
 @GetMapping("/internal/catalog/snapshot")
 public List<Map<String,Object>> snapshot(){return db.queryForList("SELECT id,title,topic,quantity,price FROM books");}
 @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
 public void initialSync(){
  if(!follower()) return;
  for(int attempt=0;attempt<30;attempt++){
   try {
    @SuppressWarnings("unchecked")
    List<Map<String,Object>> rows=http.getForObject(primary+"/internal/catalog/snapshot",List.class);
    if(rows!=null){for(var row:rows) apply(row);return;}
   }catch(Exception ignored){}
   try{Thread.sleep(1000);}catch(InterruptedException ex){Thread.currentThread().interrupt();return;}
  }
  throw new IllegalStateException("Catalog follower could not synchronize");
 }
 @PostMapping("/internal/catalog/replicate")
 public void apply(@RequestBody Map<String,Object> row){
  if(!follower()) throw new IllegalStateException("Only follower accepts replication");
  db.update("INSERT INTO books(id,title,topic,quantity,price) VALUES(?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET title=excluded.title,topic=excluded.topic,quantity=excluded.quantity,price=excluded.price",
   row.get("id"),row.get("title"),row.get("topic"),row.get("quantity"),row.get("price"));
 }
}
