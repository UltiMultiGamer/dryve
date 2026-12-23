package ru.dryve.app;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import ru.dryve.domain.CarClass;
import ru.dryve.domain.Customer;
import ru.dryve.domain.FuelCar;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Money;
import ru.dryve.domain.Usage;
import ru.dryve.domain.VehicleStatus;
import ru.dryve.eligibility.EligibilityPolicy;
import ru.dryve.fleet.NearestNeighborPlanner;
import ru.dryve.fleet.ServiceDispatcher;
import ru.dryve.fleet.TwoOptPlanner;
import ru.dryve.geo.Polygon;
import ru.dryve.geo.Zone;
import ru.dryve.geo.ZoneMap;
import ru.dryve.pricing.Invoice;
import ru.dryve.pricing.PackageTariff;
import ru.dryve.pricing.PerMinuteTariff;
import ru.dryve.pricing.SurgePolicy;
import ru.dryve.pricing.Tariff;
import ru.dryve.pricing.TariffSelector;
import ru.dryve.repository.InMemoryTripRepository;
import ru.dryve.repository.InMemoryVehicleRepository;
import ru.dryve.search.SearchCriteria;
import ru.dryve.search.VehicleSearch;
import ru.dryve.trip.Trip;

/** Демонстрационный сценарий: mvn -q compile exec:java */
public final class Demo {

    private Demo() { }

    /** Часы, которые можно переводить вручную. */
    static final class ManualClock extends Clock {
        private Instant now;

        ManualClock(Instant start) { now = start; }
        void advance(Duration d) { now = now.plus(d); }
        @Override public Instant instant() { return now; }
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
    }

    public static void main(String[] args) {
        ManualClock clock = new ManualClock(Instant.parse("2026-11-20T09:00:00Z"));
        InMemoryVehicleRepository vehicles = new InMemoryVehicleRepository();
        vehicles.save(new FuelCar(1, "А101ВЕ777", "Hyundai Elantra", CarClass.ECONOMY,
                new GeoPoint(55.7600, 37.6250), VehicleStatus.AVAILABLE, 70, 50));
        vehicles.save(new FuelCar(2, "В102КМ777", "Toyota Camry", CarClass.COMFORT,
                new GeoPoint(55.7540, 37.6100), VehicleStatus.AVAILABLE, 12, 60));

        Polygon mkad = new Polygon(List.of(new GeoPoint(55.911, 37.588), new GeoPoint(55.819, 37.838),
                new GeoPoint(55.622, 37.770), new GeoPoint(55.610, 37.471), new GeoPoint(55.789, 37.372)));
        ZoneMap zones = new ZoneMap(List.of(new Zone(1, "Москва в пределах МКАД", Zone.Kind.FINISH, Money.ZERO, mkad)));

        Tariff minute = new PerMinuteTariff(1, "Поминутный", CarClass.ECONOMY,
                new BigDecimal("11.90"), new BigDecimal("4.50"), 20);
        Tariff threeHours = new PackageTariff(3, "3 часа", CarClass.ECONOMY, new BigDecimal("11.90"),
                new BigDecimal("4.50"), 20, 180, new BigDecimal("1690"), 70, new BigDecimal("12"));

        BookingService service = new BookingService(vehicles, new InMemoryTripRepository(),
                EligibilityPolicy.standard(), zones, SurgePolicy.RATIO, clock);
        Customer me = new Customer(1, "Демо Пользователь", LocalDate.of(2003, 4, 2), LocalDate.of(2022, 7, 1),
                Customer.Verification.VERIFIED, 4.9);

        GeoPoint here = new GeoPoint(55.7558, 37.6173);
        System.out.println("1. Ближайшие автомобили:");
        new VehicleSearch().findNearest(vehicles.findAll(), SearchCriteria.near(here).withRadius(2))
                .forEach(h -> System.out.printf("   %s — %.2f км%n", h.vehicle(), h.distanceKm()));

        Trip trip = service.reserve(me, 1, minute);
        clock.advance(Duration.ofMinutes(23));
        service.start(trip);
        clock.advance(Duration.ofMinutes(38));
        service.park(trip);
        clock.advance(Duration.ofMinutes(14));
        service.resume(trip);
        clock.advance(Duration.ofMinutes(23));
        Invoice invoice = service.finish(trip, new GeoPoint(55.7300, 37.6000), 31.4);
        System.out.println("2. Использование: " + trip.usage(31.4));
        System.out.println("3. Счёт: " + invoice.total() + " по тарифу «" + invoice.tariff().name() + "»");

        Usage longTrip = new Usage(0, 170, 10, 65);
        new TariffSelector().cheapest(List.of(minute, threeHours), longTrip, BigDecimal.ONE)
                .ifPresent(q -> System.out.println("4. Для поездки на 3 часа выгоднее: " + q.tariff().name()
                        + " (" + q.cost() + ")"));

        ServiceDispatcher dispatcher = new ServiceDispatcher(new TwoOptPlanner(new NearestNeighborPlanner()));
        System.out.println("5. Маршрут заправщика: " + dispatcher.plan(new GeoPoint(55.75, 37.60), vehicles.findAll(), 10));
    }
}
