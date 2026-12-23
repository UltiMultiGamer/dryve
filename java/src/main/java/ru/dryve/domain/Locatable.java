package ru.dryve.domain;

/** Объект, имеющий положение на карте. */
public interface Locatable {
    GeoPoint location();

    default double distanceTo(GeoPoint point) {
        return location().distanceKm(point);
    }
}
