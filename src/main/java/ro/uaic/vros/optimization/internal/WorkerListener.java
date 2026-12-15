package ro.uaic.vros.optimization.internal;
import org.springframework.stereotype.Component;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tools.jackson.databind.ObjectMapper;
@Component public class WorkerListener {
 private final RabbitTemplate rabbit;private final ObjectMapper json;
 public WorkerListener(RabbitTemplate r,ObjectMapper j){rabbit=r;json=j;}
 private void publish(Protocol.Event e){rabbit.convertAndSend(Protocol.EVENT,json.writeValueAsString(e));}
 @RabbitListener(queues=Protocol.REQUEST) public void process(String payload){
  var req=json.readValue(payload,Protocol.Request.class);
  publish(new Protocol.Event(req.id(),"ACKNOWLEDGED",null,null));
  if(req.vehicles()==null||req.deliveries()==null)throw new IllegalArgumentException("Invalid request");
  publish(new Protocol.Event(req.id(),"COMPLETED",new GreedySolver().solve(req),null));
 }
 @RabbitListener(queues=Protocol.DEAD) public void dead(String payload){
  try{var req=json.readValue(payload,Protocol.Request.class);publish(new Protocol.Event(req.id(),"FAILED",null,"Retry limit exceeded"));}
  catch(Exception e){System.err.println("Dead-letter processing failed: "+e.getMessage());}
 }
}

