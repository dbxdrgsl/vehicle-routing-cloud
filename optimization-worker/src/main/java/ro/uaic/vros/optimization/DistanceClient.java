package ro.uaic.vros.optimization;
import java.time.Duration;
import java.util.function.Supplier;
import io.github.resilience4j.retry.*;
import io.github.resilience4j.circuitbreaker.*;
import io.github.resilience4j.bulkhead.*;
import io.github.resilience4j.ratelimiter.*;
import io.github.resilience4j.micrometer.tagged.*;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
@Component
public class DistanceClient {
 public record Estimate(double kilometers,String source){}
 public record Settings(String url,boolean enabled,int timeout,int attempts,int retryDelay,int window,int openMs,int concurrency,int rate,int ratePeriod){}
 private final RestClient http;
 private final Settings settings;
 final CircuitBreaker breaker; final Bulkhead bulkhead; final RateLimiter rate; final Retry retry;
 private final MeterRegistry meters;
 @org.springframework.beans.factory.annotation.Autowired
 public DistanceClient(@Value("${distance.base-url}") String url,@Value("${distance.resilience.enabled:true}") boolean enabled,
 @Value("${distance.timeout-ms:600}") int timeout,@Value("${distance.retry-attempts:3}") int attempts,
 @Value("${distance.retry-delay-ms:100}") int delay,@Value("${distance.breaker-window:4}") int window,
 @Value("${distance.breaker-open-ms:2000}") int open,@Value("${distance.bulkhead-limit:4}") int concurrency,
 @Value("${distance.rate-limit:100}") int limit,@Value("${distance.rate-period-ms:1000}") int period,MeterRegistry meters, @org.springframework.beans.factory.annotation.Qualifier("distanceDiscoveryBuilder") org.springframework.beans.factory.ObjectProvider<RestClient.Builder> builder){
  this(new Settings(url,enabled,timeout,attempts,delay,window,open,concurrency,limit,period),meters,builder.getIfAvailable(RestClient::builder));
 }
 DistanceClient(Settings s,MeterRegistry m){this(s,m,RestClient.builder());}
 DistanceClient(Settings s,MeterRegistry m,RestClient.Builder builder){
  settings=s;meters=m;
  var f=new SimpleClientHttpRequestFactory();f.setConnectTimeout(Duration.ofMillis(s.timeout()));f.setReadTimeout(Duration.ofMillis(s.timeout()));
  http=builder.baseUrl(s.url()).requestFactory(f).build();
  var rr=RetryRegistry.of(RetryConfig.custom().maxAttempts(s.attempts()).waitDuration(Duration.ofMillis(s.retryDelay())).retryOnException(DistanceClient::transientFailure).build());
  retry=rr.retry("distance");TaggedRetryMetrics.ofRetryRegistry(rr).bindTo(m);
  var cr=CircuitBreakerRegistry.of(CircuitBreakerConfig.custom().slidingWindowSize(s.window()).minimumNumberOfCalls(s.window()).failureRateThreshold(50).waitDurationInOpenState(Duration.ofMillis(s.openMs())).permittedNumberOfCallsInHalfOpenState(2).recordException(DistanceClient::transientFailure).ignoreException(e->!transientFailure(e)).build());
  breaker=cr.circuitBreaker("distance");TaggedCircuitBreakerMetrics.ofCircuitBreakerRegistry(cr).bindTo(m);
  var br=BulkheadRegistry.of(BulkheadConfig.custom().maxConcurrentCalls(s.concurrency()).maxWaitDuration(Duration.ZERO).build());
  bulkhead=br.bulkhead("distance");TaggedBulkheadMetrics.ofBulkheadRegistry(br).bindTo(m);
  var lr=RateLimiterRegistry.of(RateLimiterConfig.custom().limitForPeriod(s.rate()).limitRefreshPeriod(Duration.ofMillis(s.ratePeriod())).timeoutDuration(Duration.ZERO).build());
  rate=lr.rateLimiter("distance");TaggedRateLimiterMetrics.ofRateLimiterRegistry(lr).bindTo(m);
 }
 static boolean transientFailure(Throwable t){return t instanceof ResourceAccessException || (t instanceof HttpServerErrorException e && java.util.Set.of(500,502,503,504).contains(e.getStatusCode().value()));}
 private record RemoteEstimate(double kilometers){}
 private Estimate remote(Protocol.Point a,Protocol.Point b){
  meters.counter("vros.distance.http.attempts").increment();
  var result=http.get().uri(u->u.path("/api/distance").queryParam("lat1",a.lat()).queryParam("lon1",a.lon()).queryParam("lat2",b.lat()).queryParam("lon2",b.lon()).build()).headers(h->{String id=org.slf4j.MDC.get("jobId");if(id!=null)h.set("X-Correlation-ID",id);}).retrieve().body(RemoteEstimate.class);
  if(result==null)throw new ResourceAccessException("Empty remote response");
  return new Estimate(result.kilometers(),"REMOTE");
 }
 public Estimate estimate(Protocol.Point a,Protocol.Point b){
  if(!valid(a)||!valid(b))throw new IllegalArgumentException("Invalid coordinates");
  if(!settings.enabled())return remote(a,b);
  Supplier<Estimate> call=()->remote(a,b);
  // Retry only idempotent GET. Breaker counts a logical call, not each retry.
  call=Retry.decorateSupplier(retry,call);
  call=CircuitBreaker.decorateSupplier(breaker,call);
  call=Bulkhead.decorateSupplier(bulkhead,call);
  call=RateLimiter.decorateSupplier(rate,call);
  try{return call.get();}
  catch(RuntimeException e){
   if(!transientFailure(e)&&!(e instanceof CallNotPermittedException)&&!(e instanceof BulkheadFullException)&&!(e instanceof RequestNotPermitted))throw e;
   org.slf4j.LoggerFactory.getLogger(DistanceClient.class).debug("Using local distance fallback: {}",e.getClass().getSimpleName());
   meters.counter("vros.distance.fallback","reason",e.getClass().getSimpleName()).increment();
   return new Estimate(a.distance(b),"LOCAL_FALLBACK");
  }
 }
 private static boolean valid(Protocol.Point p){return p!=null&&Double.isFinite(p.lat())&&Double.isFinite(p.lon())&&Math.abs(p.lat())<=90&&Math.abs(p.lon())<=180;}
 public double kilometers(Protocol.Point a,Protocol.Point b){return estimate(a,b).kilometers();}
}
