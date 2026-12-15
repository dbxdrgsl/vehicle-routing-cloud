package ro.uaic.vros.optimization;

import java.util.*;
import java.util.function.ToDoubleBiFunction;

/** Capacity-constrained nearest-neighbour routing heuristic. */
public class GreedySolver {

    private final ToDoubleBiFunction<Protocol.Point, Protocol.Point> distance;

    // Local distance implementation for standalone use and existing tests.
    public GreedySolver() {
        this(Protocol.Point::distance);
    }

    // Production worker injects DistanceClient::kilometers.
    public GreedySolver(ToDoubleBiFunction<Protocol.Point, Protocol.Point> distance) {
        this.distance = distance;
    }

    public Protocol.Solution solve(Protocol.Request request) {
        // Cache each directed leg for this solve; avoid duplicate REST calls.
        record Leg(Protocol.Point from, Protocol.Point to) {}
        var cache = new HashMap<Leg, Double>();

        ToDoubleBiFunction<Protocol.Point, Protocol.Point> kilometersBetween =
                (from, to) -> cache.computeIfAbsent(
                        new Leg(from, to), leg -> distance.applyAsDouble(from, to));

        var remaining = new ArrayList<>(request.deliveries());
        var routes = new ArrayList<Protocol.Route>();

        for (var vehicle : request.vehicles()) {
            int load = 0;
            double kilometers = 0;
            var point = vehicle.depot();
            var deliveryIds = new ArrayList<Long>();

            while (true) {
                var current = point;
                int capacity = vehicle.capacity() - load;

                // Choose the closest delivery that fits. Break ties by ID.
                var next = remaining.stream()
                        .filter(delivery -> delivery.quantity() <= capacity)
                        .min(Comparator.comparingDouble(
                                (Protocol.Delivery delivery) ->
                                        kilometersBetween.applyAsDouble(current, delivery.point()))
                                .thenComparingLong(Protocol.Delivery::id));

                if (next.isEmpty()) {
                    break;
                }

                var delivery = next.get();
                kilometers += kilometersBetween.applyAsDouble(point, delivery.point());
                point = delivery.point();
                load += delivery.quantity();
                deliveryIds.add(delivery.id());
                remaining.remove(delivery);
            }

            // Close each nonempty route by returning to the depot.
            if (!deliveryIds.isEmpty()) {
                routes.add(new Protocol.Route(vehicle.id(), deliveryIds, load,
                        kilometers + kilometersBetween.applyAsDouble(point, vehicle.depot())));
            }
        }

        return new Protocol.Solution(
                routes, remaining.stream().map(Protocol.Delivery::id).toList());
    }
}
