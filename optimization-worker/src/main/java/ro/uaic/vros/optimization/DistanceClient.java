package ro.uaic.vros.optimization;

import java.time.Duration;
import java.util.Set;
import java.util.function.Supplier;

import io.github.resilience4j.retry.*;
import io.github.resilience4j.circuitbreaker.*;
import io.github.resilience4j.bulkhead.*;
import io.github.resilience4j.ratelimiter.*;
import io.github.resilience4j.micrometer.tagged.*;
import io.micrometer.core.instrument.MeterRegistry;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

/**
 * REST client used by the optimization worker to calculate distances.
 * Resilience4j protects the worker against failures of the distance service.
 */
@Component
public class DistanceClient {

    // The source is useful for demonstrating remote versus fallback results.
    public record Estimate(double kilometers, String source) {}

    public record Settings(
            String url, boolean enabled, int timeout, int attempts,
            int retryDelay, int window, int openMs, int concurrency,
            int rate, int ratePeriod) {}

    private record RemoteEstimate(double kilometers) {}

    private final RestClient http;
    private final Settings settings;
    private final MeterRegistry meters;

    // Package-visible so the resilience tests can inspect the breaker.
    final CircuitBreaker breaker;
    final Bulkhead bulkhead;
    final RateLimiter rate;
    final Retry retry;

    // 1. Load configurable policies from application.properties.
    @Autowired
    public DistanceClient(
            @Value("${distance.base-url}") String url,
            @Value("${distance.resilience.enabled:true}") boolean enabled,
            @Value("${distance.timeout-ms:600}") int timeout,
            @Value("${distance.retry-attempts:3}") int attempts,
            @Value("${distance.retry-delay-ms:100}") int delay,
            @Value("${distance.breaker-window:4}") int window,
            @Value("${distance.breaker-open-ms:2000}") int open,
            @Value("${distance.bulkhead-limit:4}") int concurrency,
            @Value("${distance.rate-limit:100}") int limit,
            @Value("${distance.rate-period-ms:1000}") int period,
            MeterRegistry meters) {

        this(new Settings(url, enabled, timeout, attempts, delay,
                window, open, concurrency, limit, period), meters);
    }

    // Also used by tests to supply custom resilience settings.
    DistanceClient(Settings settings, MeterRegistry meters) {
        this.settings = settings;
        this.meters = meters;

        http = createHttpClient();
        retry = createRetry();
        breaker = createCircuitBreaker();
        bulkhead = createBulkhead();
        rate = createRateLimiter();
    }

    // 2. Timeout: bound connection and read waits for each HTTP attempt.
    // These are separate timeouts, NOT an overall operation deadline.
    private RestClient createHttpClient() {
        var factory = new SimpleClientHttpRequestFactory();
        var timeout = Duration.ofMillis(settings.timeout());

        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);

        return RestClient.builder()
                .baseUrl(settings.url())
                .requestFactory(factory)
                .build();
    }

    // 3. Retry: repeat an idempotent GET only after transient failures.
    private Retry createRetry() {
        var config = RetryConfig.custom()
                .maxAttempts(settings.attempts()) // Includes the initial call.
                .waitDuration(Duration.ofMillis(settings.retryDelay()))
                .retryOnException(DistanceClient::transientFailure)
                .build();

        var registry = RetryRegistry.of(config);
        var policy = registry.retry("distance");
        TaggedRetryMetrics.ofRetryRegistry(registry).bindTo(meters);
        return policy;
    }

    // 4. Circuit breaker: stop calling a repeatedly failing service.
    // CLOSED -> OPEN -> HALF_OPEN -> CLOSED (if recovery succeeds).
    private CircuitBreaker createCircuitBreaker() {
        var config = CircuitBreakerConfig.custom()
                .slidingWindowSize(settings.window())
                .minimumNumberOfCalls(settings.window())
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofMillis(settings.openMs()))
                .permittedNumberOfCallsInHalfOpenState(2)
                .recordException(DistanceClient::transientFailure)
                .ignoreException(error -> !transientFailure(error))
                .build();

        var registry = CircuitBreakerRegistry.of(config);
        var policy = registry.circuitBreaker("distance");
        TaggedCircuitBreakerMetrics.ofCircuitBreakerRegistry(registry).bindTo(meters);
        return policy;
    }

    // 5. Bulkhead: restrict how many logical calls can execute concurrently.
    private Bulkhead createBulkhead() {
        var config = BulkheadConfig.custom()
                .maxConcurrentCalls(settings.concurrency())
                .maxWaitDuration(Duration.ZERO) // Reject rather than wait.
                .build();

        var registry = BulkheadRegistry.of(config);
        var policy = registry.bulkhead("distance");
        TaggedBulkheadMetrics.ofBulkheadRegistry(registry).bindTo(meters);
        return policy;
    }

    // 6. Rate limiter: restrict the number of logical calls per time window.
    private RateLimiter createRateLimiter() {
        var config = RateLimiterConfig.custom()
                .limitForPeriod(settings.rate())
                .limitRefreshPeriod(Duration.ofMillis(settings.ratePeriod()))
                .timeoutDuration(Duration.ZERO) // Reject rather than wait.
                .build();

        var registry = RateLimiterRegistry.of(config);
        var policy = registry.rateLimiter("distance");
        TaggedRateLimiterMetrics.ofRateLimiterRegistry(registry).bindTo(meters);
        return policy;
    }

    // 7. The actual synchronous REST request to the independent service.
    private Estimate remote(Protocol.Point from, Protocol.Point to) {
        meters.counter("vros.distance.http.attempts").increment();

        var result = http.get()
                .uri(uri -> uri.path("/api/distance")
                        .queryParam("lat1", from.lat())
                        .queryParam("lon1", from.lon())
                        .queryParam("lat2", to.lat())
                        .queryParam("lon2", to.lon())
                        .build())
                .retrieve()
                .body(RemoteEstimate.class);

        if (result == null) {
            throw new ResourceAccessException("Empty remote response");
        }

        return new Estimate(result.kilometers(), "REMOTE");
    }

    // 8. Apply resilience policies around the remote operation.
    public Estimate estimate(Protocol.Point from, Protocol.Point to) {
        if (!valid(from) || !valid(to)) {
            throw new IllegalArgumentException("Invalid coordinates");
        }

        // Raw mode is used to demonstrate the effect of disabling resilience.
        if (!settings.enabled()) {
            return remote(from, to);
        }

        Supplier<Estimate> call = () -> remote(from, to);

        // Each decorator wraps the previous one; execution runs outside-in:
        // Rate limiter -> Bulkhead -> Circuit breaker -> Retry -> HTTP.
        // The breaker observes the outcome AFTER retries. Admission limits
        // therefore count logical calls, not individual HTTP attempts.
        call = Retry.decorateSupplier(retry, call);
        call = CircuitBreaker.decorateSupplier(breaker, call);
        call = Bulkhead.decorateSupplier(bulkhead, call);
        call = RateLimiter.decorateSupplier(rate, call);

        try {
            return call.get();
        } catch (RuntimeException error) {
            // 9. Fallback: only recover from expected availability failures.
            // Programming errors and invalid requests must still propagate.
            if (!canFallback(error)) {
                throw error;
            }

            meters.counter("vros.distance.fallback",
                    "reason", error.getClass().getSimpleName()).increment();

            // Same Haversine approximation, calculated without the network.
            return new Estimate(from.distance(to), "LOCAL_FALLBACK");
        }
    }

    // A temporary network error or selected HTTP 5xx response can be retried.
    static boolean transientFailure(Throwable error) {
        return error instanceof ResourceAccessException
                || (error instanceof HttpServerErrorException serverError
                    && Set.of(500, 502, 503, 504)
                          .contains(serverError.getStatusCode().value()));
    }

    private static boolean canFallback(RuntimeException error) {
        return transientFailure(error)
                || error instanceof CallNotPermittedException
                || error instanceof BulkheadFullException
                || error instanceof RequestNotPermitted;
    }

    private static boolean valid(Protocol.Point point) {
        return point != null
                && Double.isFinite(point.lat())
                && Double.isFinite(point.lon())
                && Math.abs(point.lat()) <= 90
                && Math.abs(point.lon()) <= 180;
    }

    // Interface consumed by GreedySolver; the demo exposes the source as well.
    public double kilometers(Protocol.Point from, Protocol.Point to) {
        return estimate(from, to).kilometers();
    }
}
