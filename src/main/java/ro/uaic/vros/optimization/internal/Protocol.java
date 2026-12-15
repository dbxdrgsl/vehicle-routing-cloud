package ro.uaic.vros.optimization.internal;
import java.util.List;
import java.util.UUID;
public final class Protocol {
 public static final String REQUEST="vros.optimization.request", EVENT="vros.optimization.event", DEAD="vros.optimization.dead";
 public record Point(double lat,double lon) {
  public static Point parse(String s) { var a=s.split(","); if(a.length!=2) throw new IllegalArgumentException("Invalid coordinates"); return new Point(Double.parseDouble(a[0].trim()),Double.parseDouble(a[1].trim())); }
  public double distance(Point b) { double x=Math.toRadians(b.lat-lat), y=Math.toRadians(b.lon-lon); double h=Math.pow(Math.sin(x/2),2)+Math.cos(Math.toRadians(lat))*Math.cos(Math.toRadians(b.lat))*Math.pow(Math.sin(y/2),2); return 6371*2*Math.asin(Math.sqrt(Math.min(1,h))); }
 }
 public record Vehicle(long id,int capacity,Point depot){}
 public record Delivery(long id,int quantity,Point point){}
 public record Request(UUID id,long scenarioId,List<Vehicle> vehicles,List<Delivery> deliveries){}
 public record Route(long vehicleId,List<Long> deliveries,int load,double kilometers){}
 public record Solution(List<Route> routes,List<Long> unassigned){}
 public record Event(UUID id,String status,Solution solution,String error){}
}
