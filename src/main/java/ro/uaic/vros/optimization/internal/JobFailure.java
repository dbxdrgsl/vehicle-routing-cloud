package ro.uaic.vros.optimization.internal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
@Service public class JobFailure {
 private final JobRepository jobs;
 public JobFailure(JobRepository j){jobs=j;}
 @Transactional(propagation=Propagation.REQUIRES_NEW) public void record(UUID id,String error){var job=jobs.findById(id).orElseThrow();job.status="FAILED";job.error=error;jobs.save(job);}
}
