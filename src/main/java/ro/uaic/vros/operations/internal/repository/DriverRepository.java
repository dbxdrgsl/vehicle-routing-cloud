package ro.uaic.vros.operations.internal.repository;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.uaic.vros.operations.internal.model.Driver;
public interface DriverRepository extends JpaRepository<Driver, Long> {
    // LAB4: Derived lookup used by the idempotent CommandLineRunner demo.
    Optional<Driver> findByEmailIgnoreCase(String email);
}
