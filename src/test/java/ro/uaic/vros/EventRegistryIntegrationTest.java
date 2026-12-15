package ro.uaic.vros;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import ro.uaic.vros.operations.internal.service.ScenarioService;
import java.util.Set;
import static org.assertj.core.api.Assertions.assertThat;
@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:registry;DB_CLOSE_DELAY=-1",
 "spring.datasource.username=sa","spring.datasource.password=",
 "spring.jpa.hibernate.ddl-auto=create-drop","spring.sql.init.mode=never",
 "spring.rabbitmq.listener.simple.auto-startup=false"})
@ActiveProfiles("dev")
class EventRegistryIntegrationTest {
 @Autowired ScenarioService scenarios;
 @Autowired JdbcTemplate jdbc;
 @Test void publicationIsPersistedAndCompletedAfterCommit() {
  var scenario=scenarios.create("Registry scenario",Set.of(),Set.of());
  assertThat(scenario.getId()).isNotNull();
  assertThat(jdbc.queryForObject("select count(*) from event_publication where completion_date is not null and event_type like '%ScenarioCreated'", Long.class)).isEqualTo(1L);
 }
}
