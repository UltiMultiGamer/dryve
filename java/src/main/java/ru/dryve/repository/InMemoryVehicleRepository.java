package ru.dryve.repository;

import ru.dryve.domain.Vehicle;

public class InMemoryVehicleRepository extends InMemoryRepository<Vehicle, Long> implements VehicleRepository {

    public InMemoryVehicleRepository() {
        super(Vehicle::id);
    }
}
