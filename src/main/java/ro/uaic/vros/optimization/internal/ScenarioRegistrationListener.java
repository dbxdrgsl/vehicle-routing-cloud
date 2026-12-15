package ro.uaic.vros.optimization.internal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import ro.uaic.vros.operations.api.ScenarioCreated;
@Component
class ScenarioRegistrationListener {
    private static final Logger log = LoggerFactory.getLogger(ScenarioRegistrationListener.class);
    @TransactionalEventListener
    void scenarioCreated(ScenarioCreated event) {
        log.info("Routing scenario {} ({}) is registered for optimization", event.scenarioId(), event.name());
    }
}
