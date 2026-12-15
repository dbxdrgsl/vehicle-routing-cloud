package ro.uaic.vros.identity.internal;
import java.net.URI;
import java.time.OffsetDateTime;
import java.time.Duration;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;
@RestController @RequestMapping("/api/delivery-requests")
public class DeliveryRequestGateway {
 private final RestClient client;
 public DeliveryRequestGateway(@Value("${delivery.requests.url:http://127.0.0.1:8093}") String url){
  var f=new SimpleClientHttpRequestFactory();f.setConnectTimeout(Duration.ofMillis(500));f.setReadTimeout(Duration.ofSeconds(2));
  client=RestClient.builder().baseUrl(url).requestFactory(f).build();
 }
 public record Submission(@NotNull @Positive Long customerId,@Positive int quantity,@Size(max=1000) String notes){}
 public record Request(UUID id,long customerId,int quantity,String notes,OffsetDateTime submittedAt){}
 @PostMapping @PreAuthorize("hasRole('ADMIN') or (hasRole('CUSTOMER') and @ownershipSecurity.ownsCustomer(authentication.name, #input.customerId()))")
 public ResponseEntity<Request> submit(@Valid @RequestBody Submission input){
  try{
   var result=client.post().uri("/api/delivery-requests").body(input).retrieve().body(Request.class);
   return ResponseEntity.created(URI.create("/api/delivery-requests/"+result.id())).body(result);
  }catch(RestClientException ex){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Delivery request service unavailable",ex);}
 }
 @GetMapping("/{id}") @PreAuthorize("hasRole('ADMIN')")
 public Request get(@PathVariable UUID id){
  try{return client.get().uri("/api/delivery-requests/{id}",id).retrieve().body(Request.class);}
  catch(HttpClientErrorException.NotFound ex){throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Request not found");}
  catch(RestClientException ex){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Delivery request service unavailable",ex);}
 }
}
