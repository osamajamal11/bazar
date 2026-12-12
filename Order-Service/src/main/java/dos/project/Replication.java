package dos.project;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import java.util.Map;
import java.util.List;
@RestController
public class Replication {
 private final JdbcTemplate db;
 private final RestTemplate http=new RestTemplate();
 @Value("${replica.primary-url:}") String primary;
 @Value("${replica.peer-url:}") String peer;
 public Replication(JdbcTemplate db){this.db=db;}
 public boolean follower(){return !primary.isBlank();}
 public Object forward(int id){return http.postForObject(primary+"/api/order/purchase/"+id,null,Object.class);}
 public void replicate(int id){
  if(!peer.isBlank()) {
   var row=db.queryForMap("SELECT id,book_id,title,purchased_at FROM orders WHERE id=?",id);
   http.postForEntity(peer+"/internal/order/replicate",row,Void.class);
  }
 }
 @GetMapping("/internal/order/snapshot")
 public List<Map<String,Object>> snapshot(){return db.queryForList("SELECT id,book_id,title,purchased_at FROM orders");}
 @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
 public void initialSync(){
  if(!follower()) return;
  for(int attempt=0;attempt<30;attempt++){
   try {
    @SuppressWarnings("unchecked")
    List<Map<String,Object>> rows=http.getForObject(primary+"/internal/order/snapshot",List.class);
    if(rows!=null){for(var row:rows) apply(row);return;}
   }catch(Exception ignored){}
   try{Thread.sleep(1000);}catch(InterruptedException ex){Thread.currentThread().interrupt();return;}
  }
  throw new IllegalStateException("Order follower could not synchronize");
 }
 @PostMapping("/internal/order/replicate")
 public void apply(@RequestBody Map<String,Object> row){
  if(!follower()) throw new IllegalStateException("Only follower accepts replication");
  db.update("INSERT INTO orders(id,book_id,title,purchased_at) VALUES(?,?,?,?) ON CONFLICT(id) DO NOTHING",
   row.get("id"),row.get("book_id"),row.get("title"),row.get("purchased_at"));
 }
}
