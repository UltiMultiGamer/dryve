package ru.dryve.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Политика коэффициента спроса (стратегия). */
public interface SurgePolicy {

    BigDecimal coefficient(int availableCars, int activeRequests);

    /** Без повышения — используется по умолчанию и в тестах. */
    SurgePolicy NONE = (cars, requests) -> BigDecimal.ONE;

    /** +0,1 за каждые 0,5 превышения спроса над предложением, не более 2,0. */
    SurgePolicy RATIO = (cars, requests) -> {
        double cap = 2.0;
        if (cars <= 0) {
            return BigDecimal.valueOf(cap).setScale(2, RoundingMode.HALF_UP);
        }
        double ratio = (double) requests / cars;
        double value = ratio <= 1 ? 1.0 : Math.min(cap, 1.0 + ((int) ((ratio - 1) / 0.5) + 1) * 0.1);
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    };
}
