package ro.uaic.vros.requests;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:requests;DB_CLOSE_DELAY=-1","server.port=0"})
class DeliveryRequestTest {
 @Autowired DeliveryRequestController controller;
 @Test void savesAndRetrievesOwnData(){
  var response=controller.submit(new DeliveryRequestController.Submission(42L,3,"books"));
  assertEquals(201,response.getStatusCode().value());var submitted=response.getBody();assertNotNull(submitted);
  assertEquals(submitted,controller.get(submitted.id()));
 }
 @Test void missingRequestReturns404(){var e=assertThrows(org.springframework.web.server.ResponseStatusException.class,()->controller.get(java.util.UUID.randomUUID()));assertEquals(404,e.getStatusCode().value());}
}
