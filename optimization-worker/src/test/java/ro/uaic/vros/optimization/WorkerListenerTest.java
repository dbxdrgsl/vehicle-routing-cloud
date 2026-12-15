package ro.uaic.vros.optimization;
import org.junit.jupiter.api.Test;
import java.util.*;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class WorkerListenerTest {
 @Test void publishesAckAndResult(){var r=mock(RabbitTemplate.class);var j=JsonMapper.builder().build();var id=UUID.randomUUID();new WorkerListener(r,j).process(j.writeValueAsString(new Protocol.Request(id,1,List.of(),List.of())));var c=org.mockito.ArgumentCaptor.forClass(String.class);verify(r,times(2)).convertAndSend(eq(Protocol.EVENT),(Object)c.capture(),any(org.springframework.amqp.core.MessagePostProcessor.class));assertEquals("ACKNOWLEDGED",j.readValue(c.getAllValues().get(0),Protocol.Event.class).status());assertEquals("COMPLETED",j.readValue(c.getAllValues().get(1),Protocol.Event.class).status());}
 @Test void failedRequestAndDeadLetter(){var r=mock(RabbitTemplate.class);var j=JsonMapper.builder().build();var w=new WorkerListener(r,j);var id=UUID.randomUUID();var p=j.writeValueAsString(new Protocol.Request(id,1,null,null));assertThrows(IllegalArgumentException.class,()->w.process(p));w.dead(p);verify(r).convertAndSend(eq(Protocol.EVENT),(Object)contains("FAILED"),any(org.springframework.amqp.core.MessagePostProcessor.class));}
}
