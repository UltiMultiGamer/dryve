package ru.dryve.geo;

import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Money;

/** Зона на карте с правилом завершения поездки. */
public record Zone(long id, String name, Kind kind, Money finishFee, Polygon polygon) {

    /** Вид зоны; меньший приоритет важнее при пересечении зон. */
    public enum Kind {
        FORBIDDEN(0), PAID(1), FINISH(2);

        private final int priority;

        Kind(int priority) {
            this.priority = priority;
        }

        public int priority() {
            return priority;
        }
    }

    public boolean contains(GeoPoint point) {
        return polygon.contains(point);
    }

    public boolean allowsFinish() {
        return kind != Kind.FORBIDDEN;
    }

    public Money feeForFinish() {
        return kind == Kind.PAID ? finishFee : Money.ZERO;
    }
}
