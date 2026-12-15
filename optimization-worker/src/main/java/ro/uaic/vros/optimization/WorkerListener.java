package ro.uaic.vros.optimization;
import org.springframework.stereotype.Component;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.*;
@Component public class WorkerListener {
 private static final Logger log=LoggerFactory.getLogger(WorkerListener.class);
 private final RabbitTemplate rabbit;private final ObjectMapper json;private final MeasuredOptimizer solver;
 @org.springframework.beans.factory.annotation.Autowired
 public WorkerListener(RabbitTemplate r,ObjectMapper j,MeasuredOptimizer solver){rabbit=r;json=j;this.solver=solver;}
 WorkerListener(RabbitTemplate r,ObjectMapper j){this(r,j,new MeasuredOptimizer(new GreedySolver(),new io.micrometer.core.instrument.simple.SimpleMeterRegistry()));}
 private void publish(Protocol.Event e){rabbit.convertAndSend(Protocol.EVENT,json.writeValueAsString(e),message->{message.getMessageProperties().setCorrelationId(e.id().toString());return message;});}
 @RabbitListener(queues=Protocol.REQUEST) public void process(String payload){
  var req=json.readValue(payload,Protocol.Request.class);
  try(var ignored=MDC.putCloseable("jobId",req.id().toString())){
   try{log.info("Received optimization job");publish(new Protocol.Event(req.id(),"ACKNOWLEDGED",null,null));
    if(req.vehicles()==null||req.deliveries()==null)throw new IllegalArgumentException("Invalid request");
    publish(new Protocol.Event(req.id(),"COMPLETED",solver.solve(req),null));
   }catch(RuntimeException e){log.warn("Job attempt failed; broker retry policy applies",e);throw e;}
  }
 }
 @RabbitListener(queues=Protocol.DEAD) public void dead(String payload){
  try{var req=json.readValue(payload,Protocol.Request.class);try(var ignored=MDC.putCloseable("jobId",req.id().toString())){log.error("Job exhausted broker retries");publish(new Protocol.Event(req.id(),"FAILED",null,"Retry limit exceeded"));}}
  catch(Exception e){log.error("Dead-letter processing failed",e);}
 }
}
