package ro.uaic.vros.requests;
import java.net.URI;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController @RequestMapping("/api/delivery-requests")
public class DeliveryRequestController {
 private final JdbcTemplate db;
 public DeliveryRequestController(JdbcTemplate db){this.db=db;}
 public record Submission(@NotNull @Positive Long customerId,@Positive int quantity,@Size(max=1000) String notes){}
 public record Request(UUID id,long customerId,int quantity,String notes,OffsetDateTime submittedAt){}
 @PostMapping public ResponseEntity<Request> submit(@Valid @RequestBody Submission input){
  var r=new Request(UUID.randomUUID(),input.customerId(),input.quantity(),input.notes(),OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MICROS));
  db.update("insert into delivery_requests (id,customer_id,quantity,notes,submitted_at) values (?,?,?,?,?)",r.id(),r.customerId(),r.quantity(),r.notes(),r.submittedAt());
  return ResponseEntity.created(URI.create("/api/delivery-requests/"+r.id())).body(r);
 }
 @GetMapping("/{id}") public Request get(@PathVariable UUID id){
  return db.query("select * from delivery_requests where id=?", (rs,n)->new Request(rs.getObject("id",UUID.class),rs.getLong("customer_id"),rs.getInt("quantity"),rs.getString("notes"),rs.getObject("submitted_at",OffsetDateTime.class)),id)
    .stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Request not found"));
 }
}
