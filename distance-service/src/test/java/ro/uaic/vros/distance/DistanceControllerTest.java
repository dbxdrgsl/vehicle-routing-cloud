package ro.uaic.vros.distance;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DistanceControllerTest {
 @Test void estimatesGreatCircleDistance(){var d=new DistanceController(false);assertEquals(111.195,d.estimate(47,27,48,27).kilometers(),0.01);assertEquals(0,d.estimate(47,27,47,27).kilometers());}
 @Test void rejectsInvalidCoordinates(){assertThrows(org.springframework.web.server.ResponseStatusException.class,()->new DistanceController(false).estimate(91,27,48,27));}
 @Test void demoFaultsRequireOptIn(){assertThrows(org.springframework.web.server.ResponseStatusException.class,()->new DistanceController(false).fault(1,0));var d=new DistanceController(true);d.fault(1,0);assertThrows(org.springframework.web.server.ResponseStatusException.class,()->d.estimate(47,27,48,27));assertTrue(d.estimate(47,27,48,27).kilometers()>0);}
}
