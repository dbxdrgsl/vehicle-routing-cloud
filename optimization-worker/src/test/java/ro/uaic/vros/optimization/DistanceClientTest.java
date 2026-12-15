package ro.uaic.vros.optimization;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.*;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import static org.junit.jupiter.api.Assertions.*;
class DistanceClientTest {
 HttpServer server; ExecutorService pool; AtomicInteger hits, failures; AtomicLong delay; CountDownLatch arrived;
 final Protocol.Point a=new Protocol.Point(47,27), b=new Protocol.Point(48,27);
 @BeforeEach void start() throws Exception{
  hits=new AtomicInteger();failures=new AtomicInteger();delay=new AtomicLong();arrived=new CountDownLatch(1);
  server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);pool=Executors.newCachedThreadPool();server.setExecutor(pool);
  server.createContext("/api/distance",x->{
   hits.incrementAndGet();arrived.countDown();
   try{
    if(delay.get()>0)Thread.sleep(delay.get());
    boolean fail=failures.getAndUpdate(n->Math.max(0,n-1))>0;
    byte[] data=(fail?"{}":"{\"kilometers\":123.0}").getBytes(java.nio.charset.StandardCharsets.UTF_8);
    x.getResponseHeaders().set("Content-Type","application/json");x.sendResponseHeaders(fail?503:200,data.length);x.getResponseBody().write(data);
   }catch(Exception ignored){}finally{x.close();}
  });server.start();
 }
 @AfterEach void stop(){server.stop(0);pool.shutdownNow();}
 DistanceClient client(boolean enabled,int timeout,int attempts,int window,int open,int concurrent,int rate,int period){
  return new DistanceClient(new DistanceClient.Settings("http://127.0.0.1:"+server.getAddress().getPort(),enabled,timeout,attempts,20,window,open,concurrent,rate,period),new SimpleMeterRegistry());
 }
 @Test void retryRecoversTransientFailure(){failures.set(2);var c=client(true,500,3,4,300,4,100,1000);assertEquals("REMOTE",c.estimate(a,b).source());assertEquals(3,hits.get());}
 @Test void timeoutFallsBack(){delay.set(400);var c=client(true,100,2,4,300,4,100,1000);long start=System.nanoTime();var result=c.estimate(a,b);assertEquals("LOCAL_FALLBACK",result.source());assertEquals(a.distance(b),result.kilometers(),1e-8);assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)<1200);assertEquals(2,hits.get());}
 @Test void unavailableFallsBackAndRawCallFails(){var c=client(true,200,2,4,300,4,100,1000);var raw=client(false,200,2,4,300,4,100,1000);server.stop(0);assertEquals("LOCAL_FALLBACK",c.estimate(a,b).source());assertThrows(org.springframework.web.client.ResourceAccessException.class,()->raw.estimate(a,b));}
 @Test void breakerOpensRejectsAndRecovers() throws Exception{
  failures.set(100);var c=client(true,500,1,2,400,4,100,1000);
  assertEquals("CLOSED",c.breaker.getState().name());
  c.estimate(a,b);c.estimate(a,b);assertEquals("OPEN",c.breaker.getState().name());
  int before=hits.get();assertEquals("LOCAL_FALLBACK",c.estimate(a,b).source());assertEquals(before,hits.get());
  failures.set(0);Thread.sleep(450);assertEquals("REMOTE",c.estimate(a,b).source());assertEquals("HALF_OPEN",c.breaker.getState().name());assertEquals("REMOTE",c.estimate(a,b).source());assertEquals("CLOSED",c.breaker.getState().name());
 }
 @Test void bulkheadRejectsConcurrentCallWithoutWaiting() throws Exception{
  delay.set(350);var c=client(true,1000,1,4,300,1,100,1000);
  try(var e=Executors.newVirtualThreadPerTaskExecutor()){
   var first=e.submit(()->c.estimate(a,b));assertTrue(arrived.await(2,TimeUnit.SECONDS));
   assertEquals("LOCAL_FALLBACK",c.estimate(a,b).source());assertEquals(1,hits.get());
   assertEquals("REMOTE",first.get(2,TimeUnit.SECONDS).source());
  }
 }
 @Test void rateLimiterRejectsExcess(){var c=client(true,500,1,4,300,4,1,10000);assertEquals("REMOTE",c.estimate(a,b).source());assertEquals("LOCAL_FALLBACK",c.estimate(a,b).source());assertEquals(1,hits.get());}
 @Test void noRetryOnBadRequest(){server.removeContext("/api/distance");server.createContext("/api/distance",x->{hits.incrementAndGet();x.sendResponseHeaders(400,-1);x.close();});var c=client(true,500,3,4,300,4,100,1000);assertThrows(org.springframework.web.client.HttpClientErrorException.class,()->c.estimate(a,b));assertEquals(1,hits.get());}
}
