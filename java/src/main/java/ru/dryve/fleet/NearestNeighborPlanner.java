package ru.dryve.fleet;

import java.util.ArrayList;
import java.util.List;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Locatable;

/** Жадный алгоритм «ближайший сосед». O(n²). */
public class NearestNeighborPlanner implements RoutePlanner {

    @Override
    public <T extends Locatable> List<T> plan(GeoPoint start, List<T> stops) {
        List<T> remaining = new ArrayList<>(stops);
        List<T> route = new ArrayList<>(stops.size());
        GeoPoint current = start;
        while (!remaining.isEmpty()) {
            int best = 0;
            double bestDistance = Double.MAX_VALUE;
            for (int i = 0; i < remaining.size(); i++) {
                double d = current.distanceKm(remaining.get(i).location());
                if (d < bestDistance) {
                    best = i;
                    bestDistance = d;
                }
            }
            T next = remaining.remove(best);
            route.add(next);
            current = next.location();
        }
        return route;
    }
}
