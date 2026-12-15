package ro.uaic.vros.optimization;
import java.util.*;
public class GreedySolver {
 private final java.util.function.ToDoubleBiFunction<Protocol.Point,Protocol.Point> distance;
 public GreedySolver(){this(Protocol.Point::distance);}
 public GreedySolver(java.util.function.ToDoubleBiFunction<Protocol.Point,Protocol.Point> distance){this.distance=distance;}
 public Protocol.Solution solve(Protocol.Request req){
  record Leg(Protocol.Point a,Protocol.Point b){}
  var cache=new HashMap<Leg,Double>();
  java.util.function.ToDoubleBiFunction<Protocol.Point,Protocol.Point> kmBetween=(a,b)->cache.computeIfAbsent(new Leg(a,b),k->distance.applyAsDouble(a,b));
  var remaining=new ArrayList<>(req.deliveries());var routes=new ArrayList<Protocol.Route>();
  for(var v:req.vehicles()){
   int load=0;double km=0;var point=v.depot();var ids=new ArrayList<Long>();
   while(true){
    var current=point;int capacity=v.capacity()-load;
    var next=remaining.stream().filter(d->d.quantity()<=capacity).min(Comparator.comparingDouble((Protocol.Delivery d)->kmBetween.applyAsDouble(current,d.point())).thenComparingLong(Protocol.Delivery::id));
    if(next.isEmpty())break;
    var d=next.get();km+=kmBetween.applyAsDouble(point,d.point());point=d.point();load+=d.quantity();ids.add(d.id());remaining.remove(d);
   }
   if(!ids.isEmpty())routes.add(new Protocol.Route(v.id(),ids,load,km+kmBetween.applyAsDouble(point,v.depot())));
  }
  return new Protocol.Solution(routes,remaining.stream().map(Protocol.Delivery::id).toList());
 }
}
