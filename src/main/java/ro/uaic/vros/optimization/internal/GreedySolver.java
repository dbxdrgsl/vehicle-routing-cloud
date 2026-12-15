package ro.uaic.vros.optimization.internal;
import java.util.*;
public class GreedySolver {
 public Protocol.Solution solve(Protocol.Request req){
  var remaining=new ArrayList<>(req.deliveries());var routes=new ArrayList<Protocol.Route>();
  for(var v:req.vehicles()){
   int load=0;double km=0;var point=v.depot();var ids=new ArrayList<Long>();
   while(true){
    var current=point;int capacity=v.capacity()-load;
    var next=remaining.stream().filter(d->d.quantity()<=capacity).min(Comparator.comparingDouble((Protocol.Delivery d)->current.distance(d.point())).thenComparingLong(Protocol.Delivery::id));
    if(next.isEmpty())break;
    var d=next.get();km+=point.distance(d.point());point=d.point();load+=d.quantity();ids.add(d.id());remaining.remove(d);
   }
   if(!ids.isEmpty())routes.add(new Protocol.Route(v.id(),ids,load,km+point.distance(v.depot())));
  }
  return new Protocol.Solution(routes,remaining.stream().map(Protocol.Delivery::id).toList());
 }
}

