package ru.dryve.repository;

import java.util.Collection;
import ru.dryve.domain.Vehicle;

public interface VehicleRepository extends Repository<Vehicle, Long> {

    default Collection<Vehicle> findAvailable() {
        return findAll().stream().filter(Vehicle::isAvailable).toList();
    }
}
