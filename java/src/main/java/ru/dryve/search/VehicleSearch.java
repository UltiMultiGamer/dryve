package ru.dryve.search;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import ru.dryve.domain.Vehicle;

/** Поиск ближайших свободных автомобилей. O(n log k). */
public class VehicleSearch {

    /** Найденный автомобиль с расстоянием до клиента. */
    public record Hit(Vehicle vehicle, double distanceKm) { }

    private static final Comparator<Hit> NEAREST_FIRST =
            Comparator.comparingDouble(Hit::distanceKm).thenComparingLong(h -> h.vehicle().id());

    public List<Hit> findNearest(Collection<? extends Vehicle> vehicles, SearchCriteria criteria) {
        if (criteria.limit() <= 0) {
            return List.of();
        }
        // Куча-максимум размера k: в вершине самый дальний из отобранных
        PriorityQueue<Hit> heap = new PriorityQueue<>(criteria.limit(), NEAREST_FIRST.reversed());
        for (Vehicle v : vehicles) {
            if (!matches(v, criteria)) {
                continue;
            }
            double distance = Math.round(v.distanceTo(criteria.origin()) * 1000) / 1000.0;
            if (distance > criteria.radiusKm()) {
                continue;
            }
            Hit hit = new Hit(v, distance);
            if (heap.size() < criteria.limit()) {
                heap.add(hit);
            } else if (NEAREST_FIRST.compare(hit, heap.peek()) < 0) {
                heap.poll();
                heap.add(hit);
            }
        }
        List<Hit> result = new ArrayList<>(heap);
        result.sort(NEAREST_FIRST);
        return result;
    }

    private static boolean matches(Vehicle v, SearchCriteria c) {
        return v.isAvailable()
                && c.carClass().map(cls -> cls == v.carClass()).orElse(true)
                && v.energyLevel() >= c.minEnergy();
    }
}
