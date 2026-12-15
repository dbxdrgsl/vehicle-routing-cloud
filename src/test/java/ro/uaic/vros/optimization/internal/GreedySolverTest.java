package ro.uaic.vros.optimization.internal;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class GreedySolverTest {
 @Test void nearestFirstAndCapacity(){
  var p=new Protocol.Point(47,27);
  var req=new Protocol.Request(UUID.randomUUID(),1,List.of(new Protocol.Vehicle(1,5,p)),List.of(new Protocol.Delivery(2,3,new Protocol.Point(47.1,27)),new Protocol.Delivery(1,2,new Protocol.Point(47.01,27)),new Protocol.Delivery(3,6,p)));
  var s=new GreedySolver().solve(req);
  assertEquals(List.of(1L,2L),s.routes().getFirst().deliveries());
  assertEquals(5,s.routes().getFirst().load());
  assertEquals(List.of(3L),s.unassigned());
  assertTrue(s.routes().getFirst().kilometers()>0);
 }
 @Test void emptyFleet(){var s=new GreedySolver().solve(new Protocol.Request(UUID.randomUUID(),1,List.of(),List.of(new Protocol.Delivery(1,1,new Protocol.Point(0,0)))));assertTrue(s.routes().isEmpty());assertEquals(List.of(1L),s.unassigned());}
 @Test void emptyDeliveries(){assertTrue(new GreedySolver().solve(new Protocol.Request(UUID.randomUUID(),1,List.of(),List.of())).routes().isEmpty());}
}
