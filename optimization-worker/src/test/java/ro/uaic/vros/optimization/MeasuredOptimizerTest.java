package ro.uaic.vros.optimization;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class MeasuredOptimizerTest {
 @Test void counterAndTimerRecordSuccessAndFailure(){
  var registry=new SimpleMeterRegistry();
  var optimizer=new MeasuredOptimizer(new GreedySolver(),registry);
  assertTrue(optimizer.solve(BenchmarkController.workload(5)).unassigned().isEmpty());
  var failed=new Protocol.Request(java.util.UUID.randomUUID(),1,null,null);
  assertThrows(RuntimeException.class,()->optimizer.solve(failed));
  assertEquals(2,registry.get("vros.optimization.invocations").counter().count());
  assertEquals(2,registry.get("vros.optimization.duration").timer().count());
  assertEquals(1,registry.get("vros.optimization.failures").counter().count());
 }
}
