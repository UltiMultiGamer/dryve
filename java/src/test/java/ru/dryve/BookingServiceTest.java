package ru.dryve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.dryve.app.BookingException;
import ru.dryve.app.BookingService;
import ru.dryve.domain.CarClass;
import ru.dryve.domain.Customer;
import ru.dryve.domain.FuelCar;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Money;
import ru.dryve.domain.Usage;
import ru.dryve.domain.Vehicle;
import ru.dryve.domain.VehicleStatus;
import ru.dryve.eligibility.EligibilityPolicy;
import ru.dryve.fleet.NearestNeighborPlanner;
import ru.dryve.fleet.RoutePlanner;
import ru.dryve.fleet.ServiceDispatcher;
import ru.dryve.fleet.TwoOptPlanner;
import ru.dryve.geo.Polygon;
import ru.dryve.geo.Zone;
import ru.dryve.geo.ZoneMap;
import ru.dryve.pricing.Invoice;
import ru.dryve.pricing.PerMinuteTariff;
import ru.dryve.pricing.SurgePolicy;
import ru.dryve.pricing.Tariff;
import ru.dryve.repository.InMemoryTripRepository;
import ru.dryve.repository.InMemoryVehicleRepository;
import ru.dryve.trip.Trip;
import ru.dryve.trip.TripStatus;

class BookingServiceTest {

    static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-11-20T09:00:00Z");
        void advance(int minutes) { now = now.plus(Duration.ofMinutes(minutes)); }
        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    static final Tariff MINUTE = new PerMinuteTariff(1, "Поминутный", CarClass.ECONOMY,
            new BigDecimal("11.90"), new BigDecimal("4.50"), 20);

    TestClock clock;
    InMemoryVehicleRepository vehicles;
    InMemoryTripRepository trips;
    BookingService service;
    Customer alice;
    Customer bob;

    static Polygon square(double lat0, double lon0, double lat1, double lon1) {
        return new Polygon(List.of(new GeoPoint(lat0, lon0), new GeoPoint(lat0, lon1),
                new GeoPoint(lat1, lon1), new GeoPoint(lat1, lon0)));
    }

    @BeforeEach
    void setUp() {
        clock = new TestClock();
        vehicles = new InMemoryVehicleRepository();
        trips = new InMemoryTripRepository();
        vehicles.save(new FuelCar(1, "A1", "Elantra", CarClass.ECONOMY, new GeoPoint(55.75, 37.61),
                VehicleStatus.AVAILABLE, 70, 50));
        vehicles.save(new FuelCar(2, "A2", "Porsche 911", CarClass.SPORT, new GeoPoint(55.76, 37.62),
                VehicleStatus.AVAILABLE, 90, 60));
        ZoneMap zones = new ZoneMap(List.of(
                new Zone(1, "Город", Zone.Kind.FINISH, Money.ZERO, square(55.5, 37.3, 56.0, 37.9)),
                new Zone(2, "Кремль", Zone.Kind.FORBIDDEN, Money.ZERO, square(55.749, 37.612, 55.757, 37.627)),
                new Zone(3, "Аэропорт", Zone.Kind.PAID, Money.of("300"), square(55.95, 37.38, 55.99, 37.45))));
        service = new BookingService(vehicles, trips, EligibilityPolicy.standard(), zones, SurgePolicy.NONE, clock);
        alice = new Customer(1, "Алиса", LocalDate.of(2000, 1, 1), LocalDate.of(2019, 1, 1),
                Customer.Verification.VERIFIED, 4.9);
        bob = new Customer(2, "Боб", LocalDate.of(1998, 1, 1), LocalDate.of(2018, 1, 1),
                Customer.Verification.VERIFIED, 4.7);
    }

    @Test
    void fullTripProducesInvoice() {
        Trip trip = service.reserve(alice, 1, MINUTE);
        clock.advance(25);
        service.start(trip);
        clock.advance(15);
        service.park(trip);
        clock.advance(10);
        service.resume(trip);
        clock.advance(12);
        Invoice invoice = service.finish(trip, new GeoPoint(55.70, 37.55), 12);
        // 5·4,50 + 27·11,90 + 10·4,50 = 22,50 + 321,30 + 45,00
        assertEquals(Money.of("388.80"), invoice.total());
        assertEquals(new GeoPoint(55.70, 37.55), vehicles.findById(1L).orElseThrow().location());
        assertTrue(vehicles.findById(1L).orElseThrow().isAvailable());
    }

    @Test
    void airportAddsFeeAndForbiddenZoneBlocksFinish() {
        Trip trip = service.reserve(alice, 1, MINUTE);
        service.start(trip);
        clock.advance(30);
        assertThrows(BookingException.class, () -> service.finish(trip, new GeoPoint(55.753, 37.62), 5));
        assertEquals(TripStatus.DRIVING, trip.status());
        Invoice invoice = service.finish(trip, new GeoPoint(55.97, 37.41), 30);
        assertEquals(Money.of("657.00"), invoice.total()); // 30·11,90 + 300
    }

    @Test
    void doubleBookingIsPrevented() {
        service.reserve(alice, 1, MINUTE);
        BookingException carBusy = assertThrows(BookingException.class, () -> service.reserve(bob, 1, MINUTE));
        assertEquals("автомобиль уже занят", carBusy.getMessage());
        BookingException secondTrip = assertThrows(BookingException.class, () -> service.reserve(alice, 2, MINUTE));
        assertEquals("у клиента уже есть активная поездка", secondTrip.getMessage());
    }

    @Test
    void youngDriverCannotTakeSportCar() {
        Customer young = new Customer(3, "Вера", LocalDate.of(2005, 1, 1), LocalDate.of(2024, 1, 1),
                Customer.Verification.VERIFIED, 5.0);
        BookingException e = assertThrows(BookingException.class, () -> service.reserve(young, 2, MINUTE));
        assertEquals("водитель не допущен: возраст менее 23 лет, стаж менее 3 г.", e.getMessage());
        assertTrue(vehicles.findById(2L).orElseThrow().isAvailable());
        assertEquals(VehicleStatus.RESERVED, service.reserve(alice, 2, MINUTE).vehicle().status());
    }

    @Test
    void unknownCarRejected() {
        assertThrows(BookingException.class, () -> service.reserve(alice, 99, MINUTE));
    }

    @Test
    void staleReservationsExpire() {
        Trip trip = service.reserve(alice, 1, MINUTE);
        clock.advance(30);
        assertEquals(0, service.expireStaleReservations());
        clock.advance(11);
        assertEquals(1, service.expireStaleReservations());
        assertEquals(TripStatus.EXPIRED, trip.status());
        assertTrue(vehicles.findById(1L).orElseThrow().isAvailable());
        assertEquals(Money.of("119.00"), service.estimate(MINUTE, new Usage(0, 10, 0, 3)));
    }

    @Test
    void dispatcherPlansRouteNoWorseThanGreedy() {
        List<Vehicle> fleet = new ArrayList<>();
        double[][] pts = {{55.76, 37.62, 8}, {55.70, 37.55, 40}, {55.80, 37.70, 18}, {55.74, 37.58, 12},
                {55.72, 37.66, 24}, {55.81, 37.52, 5}, {55.69, 37.71, 21}};
        for (int i = 0; i < pts.length; i++) {
            fleet.add(new FuelCar(i + 1, "S" + i, "car", CarClass.ECONOMY, new GeoPoint(pts[i][0], pts[i][1]),
                    VehicleStatus.AVAILABLE, (int) pts[i][2], 50));
        }
        GeoPoint depot = new GeoPoint(55.75, 37.60);
        ServiceDispatcher greedy = new ServiceDispatcher(new NearestNeighborPlanner());
        ServiceDispatcher improved = new ServiceDispatcher(new TwoOptPlanner(new NearestNeighborPlanner()));
        assertEquals(List.of(6L, 1L, 4L, 3L, 7L, 5L), greedy.selectForService(fleet).stream().map(Vehicle::id).toList());
        ServiceDispatcher.Plan g = greedy.plan(depot, fleet, 10);
        ServiceDispatcher.Plan o = improved.plan(depot, fleet, 10);
        assertEquals(6, o.stops().size());
        assertTrue(o.lengthKm() <= g.lengthKm());
        assertEquals(o.lengthKm(), Math.round(RoutePlanner.length(depot, o.stops()) * 100) / 100.0);
        assertEquals(2, improved.plan(depot, fleet, 2).stops().size());
        assertEquals(List.of(1, 1, 2, 2, 3, 3, 4), List.of(0, 9, 10, 14, 15, 19, 20).stream()
                .map(ServiceDispatcher::priority).toList());
    }
}
