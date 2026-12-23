package ru.dryve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.postgresql.ds.PGSimpleDataSource;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Vehicle;
import ru.dryve.domain.VehicleStatus;
import ru.dryve.repository.JdbcVehicleRepository;
import ru.dryve.search.SearchCriteria;
import ru.dryve.search.VehicleSearch;

/**
 * Интеграционный тест с PostgreSQL (схема и данные из db/schema.sql и db/seed.sql).
 * Выполняется, только если задана переменная DRYVE_JDBC_URL,
 * например jdbc:postgresql://localhost:5432/dryve?user=dryve&password=dryve
 */
@EnabledIfEnvironmentVariable(named = "DRYVE_JDBC_URL", matches = ".+")
class JdbcVehicleRepositoryIT {

    private final JdbcVehicleRepository repo = new JdbcVehicleRepository(dataSource());

    private static PGSimpleDataSource dataSource() {
        PGSimpleDataSource ds = new PGSimpleDataSource();
        ds.setUrl(System.getenv("DRYVE_JDBC_URL"));
        return ds;
    }

    @Test
    void readsSeededFleetIntoClassHierarchy() {
        Collection<Vehicle> all = repo.findAll();
        assertEquals(92, all.size());
        assertTrue(repo.findAvailable().stream().allMatch(Vehicle::isAvailable));
        assertFalse(new VehicleSearch().findNearest(repo.findAvailable(),
                SearchCriteria.near(new GeoPoint(55.7558, 37.6173)).withRadius(5)).isEmpty());
    }

    @Test
    void savesStatusAndLocation() {
        Vehicle car = repo.findById(5L).orElseThrow();
        GeoPoint original = car.location();
        VehicleStatus originalStatus = car.status();
        try {
            car.moveTo(new GeoPoint(55.7000, 37.5000));
            car.changeStatus(VehicleStatus.OFFLINE);
            repo.save(car);
            Vehicle reloaded = repo.findById(5L).orElseThrow();
            assertEquals(VehicleStatus.OFFLINE, reloaded.status());
            assertEquals(55.7000, reloaded.location().lat(), 1e-6);
        } finally {
            car.moveTo(original);
            car.changeStatus(originalStatus);
            repo.save(car);
        }
    }
}
