package ru.dryve.fleet;

import java.util.List;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Locatable;

/** Стратегия построения маршрута объезда точек из стартовой позиции. */
public interface RoutePlanner {

    <T extends Locatable> List<T> plan(GeoPoint start, List<T> stops);

    static <T extends Locatable> double length(GeoPoint start, List<T> route) {
        double total = 0;
        GeoPoint current = start;
        for (T stop : route) {
            total += current.distanceKm(stop.location());
            current = stop.location();
        }
        return total;
    }
}
