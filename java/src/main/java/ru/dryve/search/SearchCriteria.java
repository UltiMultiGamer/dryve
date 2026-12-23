package ru.dryve.search;

import java.util.Optional;
import ru.dryve.domain.CarClass;
import ru.dryve.domain.GeoPoint;

/** Параметры поиска автомобиля. */
public record SearchCriteria(GeoPoint origin, double radiusKm, int limit, Optional<CarClass> carClass, int minEnergy) {

    public static SearchCriteria near(GeoPoint origin) {
        return new SearchCriteria(origin, 3.0, 10, Optional.empty(), 0);
    }

    public SearchCriteria withRadius(double km) {
        return new SearchCriteria(origin, km, limit, carClass, minEnergy);
    }

    public SearchCriteria withLimit(int value) {
        return new SearchCriteria(origin, radiusKm, value, carClass, minEnergy);
    }

    public SearchCriteria withClass(CarClass value) {
        return new SearchCriteria(origin, radiusKm, limit, Optional.of(value), minEnergy);
    }

    public SearchCriteria withMinEnergy(int value) {
        return new SearchCriteria(origin, radiusKm, limit, carClass, value);
    }
}
