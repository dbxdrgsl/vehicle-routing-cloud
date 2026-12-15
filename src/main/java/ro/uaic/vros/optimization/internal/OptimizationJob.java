package ro.uaic.vros.optimization.internal;
import jakarta.persistence.*;
import java.util.UUID;
@Entity @Table(name="optimization_jobs")
public class OptimizationJob {
 @Id public UUID id;
 public long scenarioId;
 public String status;
 @Column(columnDefinition="text") public String solution;
 @Column(columnDefinition="text") public String error;
 protected OptimizationJob(){}
 public OptimizationJob(UUID id,long scenarioId){this.id=id;this.scenarioId=scenarioId;this.status="SUBMITTED";}
}
