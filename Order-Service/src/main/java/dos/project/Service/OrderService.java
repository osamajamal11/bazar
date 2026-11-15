package dos.project.Service;
import dos.project.Client.CatalogClient;
import dos.project.Repository.OrderRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import java.util.Map;
@Service
public class OrderService {
 private final CatalogClient catalog;
 private final OrderRepository orders;
 public OrderService(CatalogClient catalog, OrderRepository orders) { this.catalog=catalog; this.orders=orders; }
 public ResponseEntity<?> purchase(int id) {
  var book=catalog.reserve(id);
  if(book==null) return ResponseEntity.status(502).body(Map.of("error","Invalid catalog response; outcome unknown"));
  try { orders.save(id,book.getTitle()); }
  catch(org.springframework.dao.DataAccessException ex) {
   return ResponseEntity.status(503).body(Map.of("error","Stock reserved but order recording failed; do not automatically retry"));
  }
  String message="bought book "+book.getTitle();
  System.out.println(message);
  return ResponseEntity.ok(Map.of("message",message));
 }
}
