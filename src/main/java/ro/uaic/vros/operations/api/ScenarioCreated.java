package ro.uaic.vros.operations.api;
/** A new routing scenario was persisted by the owning operations module. */
public record ScenarioCreated(Long scenarioId, String name) {}
