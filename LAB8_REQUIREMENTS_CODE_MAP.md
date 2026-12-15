# Lab 8 — Domain-driven design and modular monoliths
Official requirements: https://edu.info.uaic.ro/tehnologii-java/labs/lab_08.html

| Requirement | Implementation / demonstration |
|---|---|
| Compulsory: Modulith dependencies | pom.xml: BOM 2.1.3, JDBC starter, test starter |
| Compulsory: Business modules | src/main/java/ro/uaic/vros/{operations,identity,optimization} |
| Compulsory: Architecture verification | ArchitectureTest.modulesHaveNoCyclesOrIllegalDependencies |
| Homework: Encapsulated implementations | Each module has an internal package; routing JPA entities, repositories and services are private to operations |
| Homework: Explicit API and dependencies | operations/api/RoutingOperations.java and module package-info.java files |
| Homework: Domain event | operations/api/ScenarioCreated.java; ScenarioService publishes; optimization/internal/ScenarioRegistrationListener receives after commit |
| Homework: Module test | OperationsModuleTest creates a scenario in H2 and checks the published event |
| Advanced: Persistent event publication registry | JDBC starter; spring.modulith.events.jdbc.schema-initialization.enabled=true; EventRegistryIntegrationTest verifies a persisted completed publication in H2 |
| Advanced: Named interface and illegal dependency detection | operations/api/package-info.java; consumer modules restrict dependencies to operations :: api; ArchitectureTest uses an isolated fixture with an illegal internal dependency |
| Advanced: Documentation | docs/modulith/components.puml, per-module PlantUML diagrams and AsciiDoc canvases |

## Coupling analysis

Identity and optimization depend on operations through the named public API, not its repositories or JPA entities.
Optimization also subscribes to ScenarioCreated. This avoids operations calling optimization directly.
The existing ownership authorization uses a named security bean via SpEL, so a runtime coupling remains even though Modulith's static graph has no cycles.
A future improvement is to replace that dependency with an explicit authorization contract or authenticated claims, preserving authorization semantics.
Operations retains the existing shared routing data model (customers, drivers, depots, deliveries, vehicles, scenarios) because their relational associations are cohesive for this exercise. More granular bounded contexts may be appropriate as the system grows.
The scenario event handler currently logs registration; a future projection could persist domain-specific optimization readiness. The event publication itself is persisted by the JDBC registry.
Identity stores customer/driver IDs rather than cross-module entity associations. Existing SQL foreign keys continue to enforce referential integrity.

## Verification

2026-12-08: Maven test BUILD SUCCESS, 35 tests discovered, 33 passed, 2 opt-in PostgreSQL integration tests skipped. Includes positive and negative architectural checks, module integration and full Spring context JDBC event registry verification with H2.
Not yet verified: live PostgreSQL/RabbitMQ end-to-end startup and HTTP demo. No deployment or remote push performed.
