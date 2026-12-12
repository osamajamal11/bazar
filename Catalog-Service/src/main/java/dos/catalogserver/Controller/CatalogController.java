package dos.catalogserver.Controller;

import dos.catalogserver.Model.BookInfoResult;
import dos.catalogserver.Model.BookSearchResult;
import dos.catalogserver.Model.UpdateRequest;
import dos.catalogserver.Service.CatalogService;
import dos.catalogserver.Replication;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/catalog")
public class CatalogController {
    @Autowired
    private CatalogService service;
    @Autowired private Replication replication;

    @GetMapping("/search/{topic}")
    public List<BookSearchResult> search(@PathVariable String topic) {
        return service.findByTopic(topic);
    }

    @GetMapping("/info/{id}")
    public BookInfoResult info(@PathVariable int id) {
        return service.findById(id);
    }

    @PutMapping("/update/{id}")
    public BookInfoResult update(@PathVariable int id, @RequestBody UpdateRequest request) {
        if (replication.follower()) return replication.forwardUpdate(id,request);
        synchronized (replication) {
            service.findById(id);
            replication.begin(id);
            try {
                BookInfoResult result=service.update(id,request);
                replication.replicate(id);
                return result;
            } finally { replication.end(id); }
        }
    }
}
