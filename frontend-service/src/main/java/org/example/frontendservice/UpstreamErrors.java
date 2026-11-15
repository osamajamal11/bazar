package org.example.frontendservice;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import org.springframework.http.ResponseEntity;
import java.util.Map;
@RestControllerAdvice
public class UpstreamErrors {
    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<?> upstream(RestClientResponseException ex) {
        return ResponseEntity.status(ex.getStatusCode()).header("Content-Type", "application/json").body(ex.getResponseBodyAsString());
    }
    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<?> unavailable(ResourceAccessException ex) {
        return ResponseEntity.status(503).body(Map.of("error", "Upstream service unavailable; purchase outcome may be unknown"));
    }
}
