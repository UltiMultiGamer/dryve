package ru.dryve.trip;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import ru.dryve.domain.Customer;
import ru.dryve.domain.Usage;
import ru.dryve.domain.Vehicle;
import ru.dryve.domain.VehicleStatus;
import ru.dryve.pricing.Tariff;

/**
 * Поездка — агрегат, инкапсулирующий состояние, журнал событий
 * и синхронизацию статуса автомобиля. Изменить состояние можно только
 * через методы-команды, которые проверяют допустимость перехода.
 */
public class Trip {

    /** Вид тарифицируемого интервала после события. */
    private enum Segment { RESERVE, DRIVE, PARK }

    private static final Map<TripAction, Segment> SEGMENT_AFTER = new EnumMap<>(Map.of(
            TripAction.RESERVE, Segment.RESERVE,
            TripAction.START, Segment.DRIVE,
            TripAction.RESUME, Segment.DRIVE,
            TripAction.PARK, Segment.PARK));

    private final long id;
    private final Customer customer;
    private final Vehicle vehicle;
    private final Tariff tariff;
    private final List<TripEvent> events = new ArrayList<>();
    private TripStatus status;

    private Trip(long id, Customer customer, Vehicle vehicle, Tariff tariff, Instant reservedAt) {
        this.id = id;
        this.customer = Objects.requireNonNull(customer);
        this.vehicle = Objects.requireNonNull(vehicle);
        this.tariff = Objects.requireNonNull(tariff);
        this.status = TripStatus.RESERVED;
        events.add(new TripEvent(TripAction.RESERVE, reservedAt));
        vehicle.changeStatus(VehicleStatus.RESERVED);
    }

    /** Фабричный метод: создать бронирование. */
    public static Trip reserve(long id, Customer customer, Vehicle vehicle, Tariff tariff, Instant at) {
        if (!vehicle.isAvailable()) {
            throw new IllegalStateException("автомобиль недоступен: " + vehicle.status());
        }
        return new Trip(id, customer, vehicle, tariff, at);
    }

    public void start(Instant at) {
        apply(TripAction.START, at);
        vehicle.changeStatus(VehicleStatus.IN_TRIP);
    }

    public void park(Instant at) {
        apply(TripAction.PARK, at);
    }

    public void resume(Instant at) {
        apply(TripAction.RESUME, at);
    }

    public void finish(Instant at) {
        apply(TripAction.FINISH, at);
        vehicle.changeStatus(VehicleStatus.AVAILABLE);
    }

    public void cancel(Instant at) {
        apply(TripAction.CANCEL, at);
        vehicle.changeStatus(VehicleStatus.AVAILABLE);
    }

    public void expire(Instant at) {
        apply(TripAction.EXPIRE, at);
        vehicle.changeStatus(VehicleStatus.AVAILABLE);
    }

    private void apply(TripAction action, Instant at) {
        Instant last = events.get(events.size() - 1).at();
        if (at.isBefore(last)) {
            throw new IllegalArgumentException("событие раньше предыдущего");
        }
        status = status.next(action);
        events.add(new TripEvent(action, at));
    }

    /**
     * Минуты бронирования, движения и ожидания по журналу событий. O(E).
     * Секунды суммируются по видам интервалов и округляются вверх до минут.
     */
    public Usage usage(double distanceKm) {
        long[] seconds = new long[Segment.values().length];
        for (int i = 0; i + 1 < events.size(); i++) {
            Segment segment = SEGMENT_AFTER.get(events.get(i).action());
            if (segment != null) {
                seconds[segment.ordinal()] += Duration.between(events.get(i).at(), events.get(i + 1).at()).toSeconds();
            }
        }
        int reserve = ceilMinutes(seconds[Segment.RESERVE.ordinal()]);
        return new Usage(Math.max(0, reserve - tariff.freeReserveMinutes()),
                ceilMinutes(seconds[Segment.DRIVE.ordinal()]),
                ceilMinutes(seconds[Segment.PARK.ordinal()]),
                distanceKm);
    }

    private static int ceilMinutes(long seconds) {
        return (int) ((seconds + 59) / 60);
    }

    public boolean isReservationExpired(Instant now, Duration maxReserve) {
        return status == TripStatus.RESERVED && Duration.between(reservedAt(), now).compareTo(maxReserve) > 0;
    }

    public Instant reservedAt() {
        return events.get(0).at();
    }

    public long id() { return id; }
    public Customer customer() { return customer; }
    public Vehicle vehicle() { return vehicle; }
    public Tariff tariff() { return tariff; }
    public TripStatus status() { return status; }
    public List<TripEvent> events() { return Collections.unmodifiableList(events); }
}
