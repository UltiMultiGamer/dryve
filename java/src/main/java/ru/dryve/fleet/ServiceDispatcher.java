package ru.dryve.fleet;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Vehicle;
import ru.dryve.domain.VehicleStatus;

/** Формирование маршрута заправщика по машинам с низким уровнем энергии. */
public class ServiceDispatcher {

    /** План объезда. */
    public record Plan(List<Vehicle> stops, double lengthKm) { }

    private final RoutePlanner planner;

    public ServiceDispatcher(RoutePlanner planner) {
        this.planner = planner;
    }

    public static int priority(int energyLevel) {
        if (energyLevel < 10) return 1;
        if (energyLevel < 15) return 2;
        if (energyLevel < 20) return 3;
        return 4;
    }

    /** Машины, требующие заправки, по приоритету. O(n log n). */
    public List<Vehicle> selectForService(Collection<? extends Vehicle> fleet) {
        return fleet.stream()
                .filter(v -> v.status() == VehicleStatus.AVAILABLE || v.status() == VehicleStatus.SERVICE)
                .filter(Vehicle::needsEnergyService)
                .map(Vehicle.class::cast)
                .sorted(Comparator.comparingInt((Vehicle v) -> priority(v.energyLevel()))
                        .thenComparingInt(Vehicle::energyLevel)
                        .thenComparingLong(Vehicle::id))
                .toList();
    }

    public Plan plan(GeoPoint depot, Collection<? extends Vehicle> fleet, int maxStops) {
        List<Vehicle> selected = selectForService(fleet);
        List<Vehicle> limited = selected.subList(0, Math.min(maxStops, selected.size()));
        List<Vehicle> route = planner.plan(depot, limited);
        return new Plan(route, Math.round(RoutePlanner.length(depot, route) * 100) / 100.0);
    }
}
