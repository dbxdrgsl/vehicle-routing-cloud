package ro.uaic.vros.distance;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;
@Component @RefreshScope
public class DistanceSettings {
 @Value("${distance.environment-label:local}") private String label;
 public String label(){return label;}
}
