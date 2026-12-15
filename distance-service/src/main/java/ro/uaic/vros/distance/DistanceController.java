package ro.uaic.vros.distance;

import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Independent REST microservice for geographic distance estimation. */
@RestController
public class DistanceController {

    private final boolean demo;
    private final AtomicInteger failures = new AtomicInteger();
    private volatile long delay;

    public DistanceController(@Value("${distance.demo.enabled:false}") boolean demo) {
        this.demo = demo;
    }

    public record Estimate(double kilometers) {}

    @GetMapping("/api/distance")
    public Estimate estimate(
            @RequestParam double lat1,
            @RequestParam double lon1,
            @RequestParam double lat2,
            @RequestParam double lon2) {

        if (!valid(lat1, lon1) || !valid(lat2, lon2)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid coordinates");
        }

        // Controlled failures and latency for the resilience demonstration.
        if (failures.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Simulated transient failure");
        }

        if (delay > 0) {
            try {
                Thread.sleep(delay);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
            }
        }

        // Haversine: estimate great-circle distance, not road-network distance.
        double latitudeDifference = Math.toRadians(lat2 - lat1);
        double longitudeDifference = Math.toRadians(lon2 - lon1);
        double h = Math.pow(Math.sin(latitudeDifference / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.pow(Math.sin(longitudeDifference / 2), 2);

        return new Estimate(6371 * 2 * Math.asin(Math.sqrt(Math.min(1, h))));
    }

    static boolean valid(double lat, double lon) {
        return Double.isFinite(lat) && Double.isFinite(lon)
                && Math.abs(lat) <= 90 && Math.abs(lon) <= 180;
    }

    // Demo only: fail the next N requests or deliberately slow the service.
    @PostMapping("/demo/fault")
    public void fault(
            @RequestParam(defaultValue = "0") int failNext,
            @RequestParam(defaultValue = "0") long delayMs) {

        if (!demo) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (failNext < 0 || failNext > 10000 || delayMs < 0 || delayMs > 10000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        failures.set(failNext);
        delay = delayMs;
    }
}
