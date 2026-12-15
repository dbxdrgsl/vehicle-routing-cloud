package ro.uaic.vros.optimization.internal;
import org.springframework.amqp.core.*;
import org.springframework.context.annotation.*;
@Configuration
public class MessagingConfig {
 @Bean Declarables optimizationQueues() {
  return new Declarables(QueueBuilder.durable(Protocol.REQUEST).deadLetterExchange("").deadLetterRoutingKey(Protocol.DEAD).build(),QueueBuilder.durable(Protocol.EVENT).build(),QueueBuilder.durable(Protocol.DEAD).build());
 }
}
