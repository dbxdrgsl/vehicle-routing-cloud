package ro.uaic.vros;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import javax.sql.DataSource;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="LAB10_VAULT_TEST",matches="true")
@ActiveProfiles({"dev","vault"})
@SpringBootTest(properties={
 "spring.datasource.url=jdbc:h2:mem:vaultdemo;DB_CLOSE_DELAY=-1",
 "spring.datasource.username=sa","spring.jpa.hibernate.ddl-auto=create-drop",
 "spring.sql.init.mode=never","spring.rabbitmq.listener.simple.auto-startup=false",
 "management.health.rabbit.enabled=false"})
class VaultIntegrationTest {
 @Autowired Environment env;
 @Autowired DataSource datasource;
 @Test void importsDatabasePasswordAndApiKeyUsingRestrictedToken()throws Exception{
  assertTrue(System.getenv("EXPECTED_VAULT_VALUE").equals(env.getProperty("spring.datasource.password")),"Database password not imported from Vault");
  assertTrue(System.getenv("EXPECTED_VAULT_API_KEY").equals(env.getProperty("vros.external.api-key")),"API key not imported from Vault");
  try(var c=datasource.getConnection()){assertTrue(c.isValid(2));}
 }
}
