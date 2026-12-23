package ru.dryve.repository;

import java.util.concurrent.atomic.AtomicLong;
import ru.dryve.trip.Trip;

public class InMemoryTripRepository extends InMemoryRepository<Trip, Long> implements TripRepository {

    private final AtomicLong sequence = new AtomicLong();

    public InMemoryTripRepository() {
        super(Trip::id);
    }

    @Override
    public long nextId() {
        return sequence.incrementAndGet();
    }
}
