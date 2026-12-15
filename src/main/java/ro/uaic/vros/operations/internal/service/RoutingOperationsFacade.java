package ro.uaic.vros.operations.internal.service;
import java.util.Comparator;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.uaic.vros.operations.api.RoutingOperations;
import ro.uaic.vros.operations.internal.repository.*;
import ro.uaic.vros.operations.internal.model.*;
@Service
@Transactional(readOnly = true)
public class RoutingOperationsFacade implements RoutingOperations {
    private final CustomerService customers;
    private final DriverRepository drivers;
    private final ScenarioRepository scenarios;
    public RoutingOperationsFacade(CustomerService customers, DriverRepository drivers, ScenarioRepository scenarios) {
        this.customers=customers; this.drivers=drivers; this.scenarios=scenarios;
    }
    @Transactional public Long registerCustomer(String name,String email,String phone,String address,String coordinates) {
        return customers.create(name,email,phone,address,coordinates).getId();
    }
    public boolean driverExists(Long id) { return drivers.existsById(id); }
    public ScenarioSnapshot scenario(long id) {
        var s=scenarios.findById(id).orElseThrow(()->new NoSuchElementException("Scenario not found"));
        return new ScenarioSnapshot(id,
            s.getVehicles().stream().filter(Vehicle::isAvailable).sorted(Comparator.comparing(Vehicle::getId))
                .map(v->new VehicleInput(v.getId(),v.getCapacity(),v.getDepot().getCoordinates())).toList(),
            s.getDeliveries().stream().sorted(Comparator.comparing(Delivery::getId))
                .map(d->new DeliveryInput(d.getId(),d.getQuantity(),d.getCustomer().getCoordinates())).toList());
    }
}
