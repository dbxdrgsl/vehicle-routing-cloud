package ro.uaic.vros.optimization;
import org.springframework.context.annotation.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.web.client.RestClient;
@Configuration
class DiscoveryConfiguration {
 @Bean @Primary
 RestClient.Builder plainRestClientBuilder(){return RestClient.builder();}

 @Bean("distanceDiscoveryBuilder") @LoadBalanced
 @ConditionalOnProperty(name="distance.discovery.enabled",havingValue="true")
 RestClient.Builder distanceDiscoveryBuilder(){return RestClient.builder();}
}
