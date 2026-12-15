package ro.uaic.vros.operations;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.PublishedEvents;
import org.springframework.test.context.TestPropertySource;
import ro.uaic.vros.operations.api.ScenarioCreated;
import ro.uaic.vros.operations.internal.service.ScenarioService;
import java.util.Set;
import static org.assertj.core.api.Assertions.assertThat;
@ApplicationModuleTest
@TestPropertySource(properties={"spring.datasource.url=jdbc:h2:mem:modulith;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.jpa.hibernate.ddl-auto=create-drop","spring.sql.init.mode=never","spring.rabbitmq.listener.simple.auto-startup=false"})
class OperationsModuleTest {
    @Autowired ScenarioService scenarios;
    @Test void creationPublishesBusinessEvent(PublishedEvents events) {
        var saved=scenarios.create("Module test scenario",Set.of(),Set.of());
        assertThat(events.ofType(ScenarioCreated.class).matching(ScenarioCreated::scenarioId,saved.getId()::equals)).hasSize(1);
    }
}