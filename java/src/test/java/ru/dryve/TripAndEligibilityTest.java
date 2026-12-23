package ru.dryve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.dryve.domain.CarClass;
import ru.dryve.domain.Customer;
import ru.dryve.domain.FuelCar;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Usage;
import ru.dryve.domain.Vehicle;
import ru.dryve.domain.VehicleStatus;
import ru.dryve.eligibility.EligibilityPolicy;
import ru.dryve.pricing.PerMinuteTariff;
import ru.dryve.pricing.Tariff;
import ru.dryve.trip.IllegalTransitionException;
import ru.dryve.trip.Trip;
import ru.dryve.trip.TripAction;
import ru.dryve.trip.TripStatus;

class TripAndEligibilityTest {

    static final Instant T0 = Instant.parse("2026-11-20T09:00:00Z");
    static final Tariff MINUTE = new PerMinuteTariff(1, "Поминутный", CarClass.ECONOMY,
            new BigDecimal("11.90"), new BigDecimal("4.50"), 20);
    static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    static Instant at(int minutes, int seconds) {
        return T0.plus(Duration.ofMinutes(minutes).plusSeconds(seconds));
    }

    static Vehicle vehicle() {
        return new FuelCar(10, "А001АА777", "Hyundai Elantra", CarClass.ECONOMY, new GeoPoint(55.75, 37.61),
                VehicleStatus.AVAILABLE, 70, 50);
    }

    static Customer customer(LocalDate birth, LocalDate license, Customer.Verification v, double rating) {
        return new Customer(1, "Тест", birth, license, v, rating);
    }

    static Customer okCustomer() {
        return customer(LocalDate.of(2000, 5, 1), LocalDate.of(2019, 6, 1), Customer.Verification.VERIFIED, 4.8);
    }

    @Test
    void happyPathSyncsVehicleStatus() {
        Vehicle car = vehicle();
        Trip trip = Trip.reserve(1, okCustomer(), car, MINUTE, at(0, 0));
        assertEquals(VehicleStatus.RESERVED, car.status());
        trip.start(at(1, 0));
        assertEquals(VehicleStatus.IN_TRIP, car.status());
        trip.park(at(2, 0));
        trip.resume(at(3, 0));
        trip.finish(at(4, 0));
        assertEquals(TripStatus.FINISHED, trip.status());
        assertEquals(VehicleStatus.AVAILABLE, car.status());
        assertEquals(5, trip.events().size());
    }

    @Test
    void usageMatchesPythonScenario() {
        Trip trip = Trip.reserve(1, okCustomer(), vehicle(), MINUTE, at(0, 0));
        trip.start(at(25, 0));
        trip.park(at(40, 10));
        trip.resume(at(50, 10));
        trip.finish(at(62, 0));
        assertEquals(new Usage(5, 27, 10, 12.5), trip.usage(12.5));
    }

    @Test
    void cannotReserveBusyCar() {
        Vehicle car = vehicle();
        Trip.reserve(1, okCustomer(), car, MINUTE, T0);
        assertThrows(IllegalStateException.class, () -> Trip.reserve(2, okCustomer(), car, MINUTE, T0));
    }

    @ParameterizedTest
    @CsvSource({"RESERVED,PARK", "RESERVED,FINISH", "DRIVING,START", "PARKED,CANCEL", "FINISHED,START",
                "CANCELLED,START", "EXPIRED,RESUME"})
    void invalidTransitions(TripStatus state, TripAction action) {
        assertTrue(state.on(action).isEmpty());
        assertThrows(IllegalTransitionException.class, () -> state.next(action));
    }

    @Test
    void eventsMustBeOrderedAndReservationExpires() {
        Trip trip = Trip.reserve(1, okCustomer(), vehicle(), MINUTE, at(10, 0));
        assertThrows(IllegalArgumentException.class, () -> trip.start(at(5, 0)));
        assertFalse(trip.isReservationExpired(at(50, 0), Duration.ofMinutes(40)));
        assertTrue(trip.isReservationExpired(at(50, 1), Duration.ofMinutes(40)));
        trip.cancel(at(51, 0));
        assertEquals(TripStatus.CANCELLED, trip.status());
        assertEquals(21, trip.usage(0).reservePaidMin()); // 41 мин брони, 20 бесплатно
    }

    @Test
    void driverOk() {
        EligibilityPolicy.Result r = EligibilityPolicy.standard().check(okCustomer(), CarClass.ECONOMY, TODAY);
        assertTrue(r.allowed());
        assertEquals(List.of(), r.reasons());
    }

    @Test
    void driverRejectionsMatchPython() {
        EligibilityPolicy policy = EligibilityPolicy.standard();
        assertEquals(List.of("документы не подтверждены"), policy.check(customer(LocalDate.of(2000, 5, 1),
                LocalDate.of(2019, 6, 1), Customer.Verification.PENDING, 4.8), CarClass.ECONOMY, TODAY).reasons());
        assertEquals(List.of("возраст менее 19 лет"), policy.check(customer(LocalDate.of(2008, 1, 1),
                LocalDate.of(2019, 6, 1), Customer.Verification.VERIFIED, 4.8), CarClass.ECONOMY, TODAY).reasons());
        assertEquals(List.of("нет водительского удостоверения"), policy.check(customer(LocalDate.of(2000, 5, 1),
                null, Customer.Verification.VERIFIED, 4.8), CarClass.ECONOMY, TODAY).reasons());
        assertEquals(List.of("стаж менее 1 г."), policy.check(customer(LocalDate.of(2000, 5, 1),
                LocalDate.of(2026, 3, 1), Customer.Verification.VERIFIED, 4.8), CarClass.ECONOMY, TODAY).reasons());
        assertEquals(List.of("рейтинг ниже 3.5"), policy.check(customer(LocalDate.of(2000, 5, 1),
                LocalDate.of(2019, 6, 1), Customer.Verification.VERIFIED, 3.0), CarClass.ECONOMY, TODAY).reasons());
        Customer debtor = okCustomer();
        debtor.addUnpaidFine();
        assertEquals(List.of("есть неоплаченные штрафы"), policy.check(debtor, CarClass.ECONOMY, TODAY).reasons());
        debtor.payFine();
        assertTrue(policy.check(debtor, CarClass.ECONOMY, TODAY).allowed());
    }

    @Test
    void premiumNeedsMoreExperience() {
        Customer young = customer(LocalDate.of(2004, 1, 1), LocalDate.of(2024, 6, 1),
                Customer.Verification.VERIFIED, 4.9);
        EligibilityPolicy policy = EligibilityPolicy.standard();
        assertTrue(policy.check(young, CarClass.ECONOMY, TODAY).allowed());
        assertEquals(List.of("возраст менее 23 лет", "стаж менее 3 г."),
                policy.check(young, CarClass.SPORT, TODAY).reasons());
    }

    @Test
    void ageBirthdayEdge() {
        assertEquals(19, customer(LocalDate.of(2007, 11, 20), null, Customer.Verification.VERIFIED, 5).ageOn(TODAY));
        assertEquals(18, customer(LocalDate.of(2007, 11, 21), null, Customer.Verification.VERIFIED, 5).ageOn(TODAY));
    }
}
