package ro.uaic.vros.optimization;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tools.jackson.databind.ObjectMapper;

/** Bridges asynchronous RabbitMQ jobs and synchronous distance calculations. */
@Component
public class WorkerListener {

    private final RabbitTemplate rabbit;
    private final ObjectMapper json;
    private final GreedySolver solver;

    @Autowired
    public WorkerListener(RabbitTemplate rabbit, ObjectMapper json, DistanceClient client) {
        this.rabbit = rabbit;
        this.json = json;
        // The solver depends on a function, not the HTTP implementation.
        this.solver = new GreedySolver(client::kilometers);
    }

    // Standalone constructor used by existing messaging tests.
    WorkerListener(RabbitTemplate rabbit, ObjectMapper json) {
        this.rabbit = rabbit;
        this.json = json;
        this.solver = new GreedySolver();
    }

    private void publish(Protocol.Event event) {
        rabbit.convertAndSend(Protocol.EVENT, json.writeValueAsString(event));
    }

    @RabbitListener(queues = Protocol.REQUEST)
    public void process(String payload) {
        var request = json.readValue(payload, Protocol.Request.class);

        // Application-level progress event, not an AMQP delivery ACK.
        publish(new Protocol.Event(request.id(), "ACKNOWLEDGED", null, null));

        if (request.vehicles() == null || request.deliveries() == null) {
            throw new IllegalArgumentException("Invalid request");
        }

        var solution = solver.solve(request);
        publish(new Protocol.Event(request.id(), "COMPLETED", solution, null));
    }

    // Rejected requests reach this queue when broker retry handling is exhausted.
    @RabbitListener(queues = Protocol.DEAD)
    public void dead(String payload) {
        try {
            var request = json.readValue(payload, Protocol.Request.class);
            publish(new Protocol.Event(request.id(), "FAILED", null, "Retry limit exceeded"));
        } catch (Exception error) {
            System.err.println("Dead-letter processing failed: " + error.getMessage());
        }
    }
}
