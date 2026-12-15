package ro.uaic.vros.operations.internal.repository;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.uaic.vros.operations.internal.model.Customer;
public interface CustomerRepository extends JpaRepository<Customer, Long> {
    // LAB4: Derived query; Spring Data parses the method name and ignores email case.
    Optional<Customer> findByEmailIgnoreCase(String email);
}
