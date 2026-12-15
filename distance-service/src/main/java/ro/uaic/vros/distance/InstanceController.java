package ro.uaic.vros.distance;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
class InstanceController {
 private final DistanceSettings settings;private final String instance;
 InstanceController(DistanceSettings settings,@Value("${server.port}") String port){this.settings=settings;this.instance=port;}
 @GetMapping("/api/instance") Map<String,String> instance(){return Map.of("instance",instance,"environment",settings.label());}
}
