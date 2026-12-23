package ru.dryve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.dryve.domain.CarClass;
import ru.dryve.domain.ElectricCar;
import ru.dryve.domain.FuelCar;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Money;
import ru.dryve.domain.Vehicle;
import ru.dryve.domain.VehicleStatus;
import ru.dryve.geo.Polygon;
import ru.dryve.geo.Zone;
import ru.dryve.geo.ZoneMap;
import ru.dryve.search.SearchCriteria;
import ru.dryve.search.VehicleSearch;

class GeoSearchTest {

    static final GeoPoint KREMLIN = new GeoPoint(55.7520, 37.6175);

    static Polygon poly(double... latLon) {
        java.util.ArrayList<GeoPoint> pts = new java.util.ArrayList<>();
        for (int i = 0; i < latLon.length; i += 2) {
            pts.add(new GeoPoint(latLon[i], latLon[i + 1]));
        }
        return new Polygon(pts);
    }

    static final Polygon SQUARE = poly(0, 0, 0, 10, 10, 10, 10, 0);
    static final Polygon U_SHAPE = poly(0, 0, 0, 3, 3, 3, 3, 2, 1, 2, 1, 1, 3, 1, 3, 0);

    @Test
    void haversineKnownDistance() {
        assertEquals(0, KREMLIN.distanceKm(KREMLIN));
        assertEquals(634, new GeoPoint(55.7558, 37.6173).distanceKm(new GeoPoint(59.9386, 30.3141)), 3);
    }

    @Test
    void invalidCoordinatesRejected() {
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(91, 0));
        assertThrows(IllegalArgumentException.class, () -> poly(0, 0, 1, 1));
    }

    @ParameterizedTest
    @CsvSource({"5,5,true", "0,5,true", "10,10,true", "11,5,false", "-1,-1,false"})
    void pointInSquare(double lat, double lon, boolean expected) {
        assertEquals(expected, SQUARE.contains(new GeoPoint(lat, lon)));
    }

    @ParameterizedTest
    @CsvSource({"0.5,1.5,true", "2,1.5,false", "2,0.5,true", "2,2.5,true"})
    void pointInConcavePolygon(double lat, double lon, boolean expected) {
        assertEquals(expected, U_SHAPE.contains(new GeoPoint(lat, lon)));
    }

    @Test
    void zoneMapAppliesPriorityAndFees() {
        ZoneMap map = new ZoneMap(List.of(
                new Zone(1, "Город", Zone.Kind.FINISH, Money.ZERO, SQUARE),
                new Zone(2, "Запрет", Zone.Kind.FORBIDDEN, Money.ZERO, poly(4, 4, 4, 6, 6, 6, 6, 4)),
                new Zone(3, "Аэропорт", Zone.Kind.PAID, Money.of("300"), poly(8, 8, 8, 12, 12, 12, 12, 8))));
        assertEquals(2, map.zoneAt(new GeoPoint(5, 5)).orElseThrow().id());
        assertTrue(map.checkFinish(new GeoPoint(1, 1)).allowed());
        assertFalse(map.checkFinish(new GeoPoint(5, 5)).allowed());
        assertEquals(Money.of("300"), map.checkFinish(new GeoPoint(9, 9)).fee());
        assertFalse(map.checkFinish(new GeoPoint(20, 20)).allowed());
    }

    static Vehicle car(long id, double lat, double lon, VehicleStatus status, CarClass cls, int fuel) {
        return new FuelCar(id, "A" + id, "Car " + id, cls, new GeoPoint(lat, lon), status, fuel, 50);
    }

    static final List<Vehicle> CARS = List.of(
            car(1, 55.7530, 37.6200, VehicleStatus.AVAILABLE, CarClass.ECONOMY, 80),
            car(2, 55.7600, 37.6300, VehicleStatus.AVAILABLE, CarClass.ECONOMY, 80),
            car(3, 55.7525, 37.6180, VehicleStatus.IN_TRIP, CarClass.ECONOMY, 80),
            car(4, 55.7700, 37.6500, VehicleStatus.AVAILABLE, CarClass.COMFORT, 80),
            car(5, 55.7521, 37.6176, VehicleStatus.AVAILABLE, CarClass.ECONOMY, 10),
            car(6, 55.9000, 37.9000, VehicleStatus.AVAILABLE, CarClass.ECONOMY, 80));

    static List<Long> ids(List<VehicleSearch.Hit> hits) {
        return hits.stream().map(h -> h.vehicle().id()).toList();
    }

    @Test
    void nearestSameAsPython() {
        VehicleSearch search = new VehicleSearch();
        SearchCriteria base = SearchCriteria.near(KREMLIN);
        assertEquals(List.of(1L, 2L, 4L), ids(search.findNearest(CARS, base.withRadius(5).withMinEnergy(20))));
        assertEquals(List.of(5L), ids(search.findNearest(CARS, base.withLimit(1))));
        assertEquals(List.of(4L), ids(search.findNearest(CARS, base.withRadius(5).withClass(CarClass.COMFORT))));
        assertTrue(search.findNearest(CARS, base.withLimit(0)).isEmpty());
        assertTrue(search.findNearest(CARS, base.withRadius(0.001)).isEmpty());
    }

    @Test
    void polymorphicEnergyAndRange() {
        Vehicle petrol = car(1, 55, 37, VehicleStatus.AVAILABLE, CarClass.ECONOMY, 24);
        ElectricCar ev = new ElectricCar(2, "E2", "EV", CarClass.COMFORT, new GeoPoint(55, 37),
                VehicleStatus.AVAILABLE, 28, 400);
        assertTrue(petrol.needsEnergyService());   // порог 25 %
        assertTrue(ev.needsEnergyService());       // порог 30 %
        assertEquals(150, petrol.rangeKm(), 1e-9); // 50 л · 24 % / 8 л на 100 км
        assertEquals(112, ev.rangeKm(), 1e-9);
        ev.charge(50);
        assertFalse(ev.needsEnergyService());
        assertThrows(IllegalArgumentException.class, () -> car(9, 55, 37, VehicleStatus.AVAILABLE, CarClass.ECONOMY, 101));
    }
}
