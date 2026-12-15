package ro.uaic.vros.optimization;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/demo")
public class DistanceDemoController {
 private final DistanceClient client;
 public DistanceDemoController(DistanceClient client){this.client=client;}
 @GetMapping("/distance") public DistanceClient.Estimate estimate(@RequestParam double lat1,@RequestParam double lon1,@RequestParam double lat2,@RequestParam double lon2){
  if(!Double.isFinite(lat1)||!Double.isFinite(lat2)||!Double.isFinite(lon1)||!Double.isFinite(lon2)||Math.abs(lat1)>90||Math.abs(lat2)>90||Math.abs(lon1)>180||Math.abs(lon2)>180)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
  return client.estimate(new Protocol.Point(lat1,lon1),new Protocol.Point(lat2,lon2));
 }
 @GetMapping("/breaker") public java.util.Map<String,String> breaker(){return java.util.Map.of("state",client.breaker.getState().name());}
}
