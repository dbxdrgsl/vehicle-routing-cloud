package ro.uaic.vros.optimization;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import org.slf4j.MDC;
@RestController @ConditionalOnProperty(name="vros.benchmark.enabled",havingValue="true")
class BenchmarkController {
 private final MeasuredOptimizer optimizer;
 BenchmarkController(MeasuredOptimizer optimizer){this.optimizer=optimizer;}
 @PostMapping("/demo/benchmark/{size}") Map<String,Object> run(@PathVariable int size){
  if(size<1||size>500)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
  var req=workload(size);
  try(var ignored=MDC.putCloseable("jobId",req.id().toString())){
   long start=System.nanoTime();var result=optimizer.solve(req);
   return Map.of("jobId",req.id(),"size",size,"elapsedMs",(System.nanoTime()-start)/1e6,"assigned",size-result.unassigned().size());
  }
 }
 static Protocol.Request workload(int size){
  var random=new Random(42);var depot=new Protocol.Point(47,27);
  var deliveries=new ArrayList<Protocol.Delivery>();
  for(int i=0;i<size;i++)deliveries.add(new Protocol.Delivery(i+1,1,new Protocol.Point(47+random.nextDouble(),27+random.nextDouble())));
  return new Protocol.Request(UUID.randomUUID(),1,List.of(new Protocol.Vehicle(1,size,depot)),deliveries);
 }
}
