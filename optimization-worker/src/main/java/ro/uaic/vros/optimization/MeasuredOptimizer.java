package ro.uaic.vros.optimization;
import io.micrometer.core.instrument.*;
import org.springframework.stereotype.Component;
import org.slf4j.*;
@Component
public class MeasuredOptimizer {
 private static final Logger log=LoggerFactory.getLogger(MeasuredOptimizer.class);
 private final GreedySolver solver; private final Counter invocations,failures; private final Timer duration;
 @org.springframework.beans.factory.annotation.Autowired
 public MeasuredOptimizer(DistanceClient client,MeterRegistry registry){this(new GreedySolver(client::kilometers),registry);}
 MeasuredOptimizer(GreedySolver solver,MeterRegistry registry){
  this.solver=solver;
  invocations=Counter.builder("vros.optimization.invocations").description("Optimization algorithm invocations including failed executions").register(registry);
  failures=Counter.builder("vros.optimization.failures").register(registry);
  duration=Timer.builder("vros.optimization.duration").description("Wall-clock duration of solver").publishPercentileHistogram().register(registry);
 }
 public Protocol.Solution solve(Protocol.Request request){
  invocations.increment();
  return duration.record(()->{
   try{log.info("Optimization started: vehicles={}, deliveries={}",request.vehicles().size(),request.deliveries().size());
    var result=solver.solve(request);
    log.info("Optimization completed: routes={}, unassigned={}",result.routes().size(),result.unassigned().size());return result;
   }catch(RuntimeException e){failures.increment();log.error("Optimization algorithm failed",e);throw e;}
  });
 }
}
