package ru.dryve.app;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import ru.dryve.domain.Customer;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Money;
import ru.dryve.domain.Usage;
import ru.dryve.domain.Vehicle;
import ru.dryve.eligibility.EligibilityPolicy;
import ru.dryve.geo.ZoneMap;
import ru.dryve.pricing.Invoice;
import ru.dryve.pricing.SurgePolicy;
import ru.dryve.pricing.Tariff;
import ru.dryve.repository.TripRepository;
import ru.dryve.repository.VehicleRepository;
import ru.dryve.trip.Trip;

/**
 * Прикладной сервис основного бизнес-процесса «аренда автомобиля в каршеринге»:
 * бронирование, начало, завершение и расчёт поездки.
 * Все зависимости передаются через конструктор (внедрение зависимостей),
 * время — через {@link Clock}, что делает сервис тестируемым.
 */
public class BookingService {

    public static final Duration MAX_RESERVE = Duration.ofMinutes(40);

    private final VehicleRepository vehicles;
    private final TripRepository trips;
    private final EligibilityPolicy eligibility;
    private final ZoneMap zones;
    private final SurgePolicy surgePolicy;
    private final Clock clock;

    public BookingService(VehicleRepository vehicles, TripRepository trips, EligibilityPolicy eligibility,
                          ZoneMap zones, SurgePolicy surgePolicy, Clock clock) {
        this.vehicles = vehicles;
        this.trips = trips;
        this.eligibility = eligibility;
        this.zones = zones;
        this.surgePolicy = surgePolicy;
        this.clock = clock;
    }

    public Trip reserve(Customer customer, long vehicleId, Tariff tariff) {
        Vehicle vehicle = vehicles.findById(vehicleId)
                .orElseThrow(() -> new BookingException("автомобиль не найден: " + vehicleId));
        EligibilityPolicy.Result check = eligibility.check(customer, vehicle.carClass(), LocalDate.now(clock));
        if (!check.allowed()) {
            throw new BookingException("водитель не допущен: " + String.join(", ", check.reasons()));
        }
        if (trips.findActiveByCustomer(customer.id()).isPresent()) {
            throw new BookingException("у клиента уже есть активная поездка");
        }
        if (!vehicle.isAvailable() || trips.findActiveByVehicle(vehicleId).isPresent()) {
            throw new BookingException("автомобиль уже занят");
        }
        Trip trip = Trip.reserve(trips.nextId(), customer, vehicle, tariff, clock.instant());
        vehicles.save(vehicle);
        return trips.save(trip);
    }

    public void start(Trip trip) {
        trip.start(clock.instant());
        vehicles.save(trip.vehicle());
    }

    public void park(Trip trip) {
        trip.park(clock.instant());
    }

    public void resume(Trip trip) {
        trip.resume(clock.instant());
    }

    /** Завершить поездку: проверка зоны, перемещение машины, расчёт счёта. */
    public Invoice finish(Trip trip, GeoPoint point, double distanceKm) {
        ZoneMap.FinishCheck check = zones.checkFinish(point);
        if (!check.allowed()) {
            throw new BookingException("завершение поездки в этом месте запрещено");
        }
        trip.finish(clock.instant());
        trip.vehicle().moveTo(point);
        vehicles.save(trip.vehicle());
        int available = vehicles.findAvailable().size();
        BigDecimal surge = surgePolicy.coefficient(available, activeTrips());
        Usage usage = trip.usage(distanceKm);
        return new Invoice(trip.tariff(), trip.tariff().cost(usage, surge), check.fee());
    }

    /** Снять просроченные бронирования; возвращает их количество. */
    public int expireStaleReservations() {
        Instant now = clock.instant();
        List<Trip> stale = trips.findAll().stream().filter(t -> t.isReservationExpired(now, MAX_RESERVE)).toList();
        stale.forEach(t -> {
            t.expire(now);
            vehicles.save(t.vehicle());
        });
        return stale.size();
    }

    private int activeTrips() {
        return (int) trips.findAll().stream().filter(t -> t.status().isActive()).count();
    }

    public Money estimate(Tariff tariff, Usage usage) {
        return tariff.cost(usage);
    }
}
