package ru.dryve.geo;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Money;

/** Карта зон города. */
public class ZoneMap {

    /** Результат проверки места завершения поездки. */
    public record FinishCheck(boolean allowed, Optional<Zone> zone, Money fee) { }

    private final List<Zone> zones;

    public ZoneMap(List<Zone> zones) {
        this.zones = List.copyOf(zones);
    }

    /** Зона с наивысшим приоритетом, содержащая точку. O(Z·V). */
    public Optional<Zone> zoneAt(GeoPoint point) {
        return zones.stream()
                .filter(z -> z.contains(point))
                .min(Comparator.comparingInt(z -> z.kind().priority()));
    }

    public FinishCheck checkFinish(GeoPoint point) {
        Optional<Zone> zone = zoneAt(point);
        boolean allowed = zone.map(Zone::allowsFinish).orElse(false);
        Money fee = allowed ? zone.get().feeForFinish() : Money.ZERO;
        return new FinishCheck(allowed, zone, fee);
    }
}
