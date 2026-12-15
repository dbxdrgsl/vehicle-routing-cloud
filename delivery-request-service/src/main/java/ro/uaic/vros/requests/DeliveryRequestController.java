package ro.uaic.vros.requests;

import java.net.URI;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Owns incoming delivery requests and their independent database. */
@RestController
@RequestMapping("/api/delivery-requests")
public class DeliveryRequestController {

    private final JdbcTemplate db;

    public DeliveryRequestController(JdbcTemplate db) {
        this.db = db;
    }

    // Request input and stored response are separate message contracts.
    public record Submission(
            @NotNull @Positive Long customerId,
            @Positive int quantity,
            @Size(max = 1000) String notes) {}

    public record Request(
            UUID id, long customerId, int quantity,
            String notes, OffsetDateTime submittedAt) {}

    // POST creates a new request; it does not create a planned VROS delivery.
    @PostMapping
    public ResponseEntity<Request> submit(@Valid @RequestBody Submission input) {
        var request = new Request(
                UUID.randomUUID(), input.customerId(), input.quantity(),
                input.notes(), OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS));

        // This service alone writes to its own delivery_requests table.
        db.update(
                "insert into delivery_requests (id,customer_id,quantity,notes,submitted_at) values (?,?,?,?,?)",
                request.id(), request.customerId(), request.quantity(),
                request.notes(), request.submittedAt());

        return ResponseEntity.created(URI.create("/api/delivery-requests/" + request.id()))
                .body(request);
    }

    // GET reads a persisted request, returning 404 when it does not exist.
    @GetMapping("/{id}")
    public Request get(@PathVariable UUID id) {
        return db.query("select * from delivery_requests where id=?",
                (row, index) -> new Request(
                        row.getObject("id", UUID.class),
                        row.getLong("customer_id"),
                        row.getInt("quantity"),
                        row.getString("notes"),
                        row.getObject("submitted_at", OffsetDateTime.class)),
                id)
                .stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Request not found"));
    }
}
