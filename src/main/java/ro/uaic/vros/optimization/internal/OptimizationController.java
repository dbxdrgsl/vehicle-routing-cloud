package ro.uaic.vros.optimization.internal;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;
@RestController @RequestMapping("/api/optimization")
public class OptimizationController {
 private final OptimizationService service; private final ObjectMapper json;
 public OptimizationController(OptimizationService s,ObjectMapper j){service=s;json=j;}
 @PostMapping("/scenarios/{id}") public ResponseEntity<OptimizationJob> submit(@PathVariable long id){return ResponseEntity.accepted().body(service.submit(id));}
 @GetMapping("/jobs/{id}") public OptimizationJob status(@PathVariable UUID id){return service.get(id);}
 @GetMapping("/jobs/{id}/solution") public ResponseEntity<?> solution(@PathVariable UUID id){var j=service.get(id);return j.solution==null?ResponseEntity.status(409).body(Map.of("status",j.status)):ResponseEntity.ok(json.readTree(j.solution));}
 @ExceptionHandler(NoSuchElementException.class) public ResponseEntity<?> missing(NoSuchElementException e){return ResponseEntity.notFound().build();}
}
