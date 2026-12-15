package ro.uaic.vros.optimization.internal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import ro.uaic.vros.operations.api.RoutingOperations;

import tools.jackson.databind.ObjectMapper;
@Service
public class OptimizationService {
 private final JobFailure jobFailure; private final RoutingOperations scenarios; private final JobRepository jobs; private final RabbitTemplate rabbit; private final ObjectMapper json;
 public OptimizationService(RoutingOperations s,JobRepository j,RabbitTemplate r,ObjectMapper m,JobFailure f){jobFailure=f;scenarios=s;jobs=j;rabbit=r;json=m;}
 @Transactional
 public OptimizationJob submit(long scenarioId){
  var s=scenarios.scenario(scenarioId);
  var id=UUID.randomUUID();
  var req=new Protocol.Request(id,scenarioId,s.vehicles().stream().map(v->new Protocol.Vehicle(v.id(),v.capacity(),Protocol.Point.parse(v.depotCoordinates()))).toList(),s.deliveries().stream().map(d->new Protocol.Delivery(d.id(),d.quantity(),Protocol.Point.parse(d.customerCoordinates()))).toList());
  var job=jobs.saveAndFlush(new OptimizationJob(id,scenarioId));
  return publishAfterCommit(job,req);
 }
 private OptimizationJob publishAfterCommit(OptimizationJob job,Protocol.Request req){
  org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization(){
   public void afterCommit(){try{rabbit.convertAndSend(Protocol.REQUEST,json.writeValueAsString(req));}catch(RuntimeException e){failPublish(job.id,e.getMessage());}}
  });return job;
 }
 private void failPublish(UUID id,String error){jobFailure.record(id,error); }
 @RabbitListener(queues=Protocol.EVENT)
 @Transactional public void event(String payload){
  var e=json.readValue(payload,Protocol.Event.class);var job=jobs.findById(e.id()).orElseThrow();
  if(Set.of("COMPLETED","FAILED").contains(job.status))return;
  job.status=e.status();job.solution=e.solution()==null?null:json.writeValueAsString(e.solution());job.error=e.error();jobs.save(job);
 }
 public OptimizationJob get(UUID id){return jobs.findById(id).orElseThrow(()->new NoSuchElementException("Job not found"));}
}
