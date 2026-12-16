package dos.catalogserver.Controller;
import dos.catalogserver.Repository.BookRepository;
import dos.catalogserver.Service.CatalogService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;



@RestController
@RequestMapping("/api/catalog")
public class ReservationController {
    private final JdbcTemplate db;
    private final CatalogService service;
    public ReservationController(JdbcTemplate db, CatalogService service) {
        this.db = db; this.service = service;
    }
    @PostMapping("/reserve/{id}")
    public ResponseEntity<?> reserve(@PathVariable int id) {
        int changed = db.update("UPDATE books SET quantity = quantity - 1 WHERE id = ? AND quantity > 0", id);
        if (changed == 0) {
            service.findById(id); // Distinguish missing book (404) from exhausted stock.
            return ResponseEntity.status(409).body(Map.of("error", "Item out of stock"));
        }
        return ResponseEntity.ok(service.findById(id));
    }
}
