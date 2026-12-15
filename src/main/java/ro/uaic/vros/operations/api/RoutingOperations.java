package ro.uaic.vros.operations.api;
import java.util.List;
public interface RoutingOperations {
    Long registerCustomer(String name, String email, String phone, String address, String coordinates);
    boolean driverExists(Long id);
    ScenarioSnapshot scenario(long id);
    record VehicleInput(long id, int capacity, String depotCoordinates) {}
    record DeliveryInput(long id, int quantity, String customerCoordinates) {}
    record ScenarioSnapshot(long id, List<VehicleInput> vehicles, List<DeliveryInput> deliveries) {}
}
