package ru.dryve.repository;

import java.util.Optional;
import ru.dryve.trip.Trip;

public interface TripRepository extends Repository<Trip, Long> {

    default Optional<Trip> findActiveByCustomer(long customerId) {
        return findAll().stream()
                .filter(t -> t.status().isActive() && t.customer().id() == customerId)
                .findFirst();
    }

    default Optional<Trip> findActiveByVehicle(long vehicleId) {
        return findAll().stream()
                .filter(t -> t.status().isActive() && t.vehicle().id() == vehicleId)
                .findFirst();
    }

    long nextId();
}
