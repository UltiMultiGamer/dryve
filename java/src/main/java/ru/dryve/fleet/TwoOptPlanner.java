package ru.dryve.fleet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Locatable;

/**
 * Декоратор: улучшает маршрут базового планировщика перестановками 2-opt.
 * O(n²) на проход, выигрыш каждой перестановки считается за O(1).
 */
public class TwoOptPlanner implements RoutePlanner {

    private final RoutePlanner initial;
    private final int maxPasses;

    public TwoOptPlanner(RoutePlanner initial, int maxPasses) {
        this.initial = initial;
        this.maxPasses = maxPasses;
    }

    public TwoOptPlanner(RoutePlanner initial) {
        this(initial, 50);
    }

    @Override
    public <T extends Locatable> List<T> plan(GeoPoint start, List<T> stops) {
        List<T> route = new ArrayList<>(initial.plan(start, stops));
        int n = route.size();
        for (int pass = 0; pass < maxPasses; pass++) {
            boolean improved = false;
            for (int i = 0; i < n - 1; i++) {
                for (int j = i + 1; j < n; j++) {
                    GeoPoint a = i == 0 ? start : route.get(i - 1).location();
                    GeoPoint b = route.get(i).location();
                    GeoPoint c = route.get(j).location();
                    double delta = a.distanceKm(c) - a.distanceKm(b);
                    if (j + 1 < n) {
                        GeoPoint d = route.get(j + 1).location();
                        delta += b.distanceKm(d) - c.distanceKm(d);
                    }
                    if (delta < -1e-9) {
                        Collections.reverse(route.subList(i, j + 1));
                        improved = true;
                    }
                }
            }
            if (!improved) {
                break;
            }
        }
        return route;
    }
}
