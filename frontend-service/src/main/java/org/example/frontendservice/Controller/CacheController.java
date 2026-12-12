package org.example.frontendservice.Controller;
import org.example.frontendservice.Service.CacheState;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/internal/cache")
public class CacheController {
 private final CacheState cache;
 public CacheController(CacheState cache){this.cache=cache;}
 @PostMapping("/begin/{id}") public void begin(@PathVariable int id){cache.begin(id);}
 @PostMapping("/end/{id}") public void end(@PathVariable int id){cache.end(id);}
}
