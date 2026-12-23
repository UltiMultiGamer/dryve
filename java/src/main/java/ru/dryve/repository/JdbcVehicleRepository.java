package ru.dryve.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import ru.dryve.domain.CarClass;
import ru.dryve.domain.ElectricCar;
import ru.dryve.domain.FuelCar;
import ru.dryve.domain.GeoPoint;
import ru.dryve.domain.Vehicle;
import ru.dryve.domain.VehicleStatus;

/**
 * Репозиторий автомобилей поверх физической модели PostgreSQL (схема dryve).
 * Отображает строки car + car_model на иерархию классов Vehicle.
 */
public class JdbcVehicleRepository implements VehicleRepository {

    private static final String SELECT = """
            SELECT c.car_id, c.plate, m.brand || ' ' || m.model AS model, m.car_class, m.fuel_type,
                   c.status, c.lat, c.lon, c.fuel_level
              FROM dryve.car c JOIN dryve.car_model m ON m.model_id = c.model_id
            """;

    private final DataSource dataSource;

    public JdbcVehicleRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Optional<Vehicle> findById(Long id) {
        List<Vehicle> found = query(SELECT + " WHERE c.car_id = ?", id);
        return found.stream().findFirst();
    }

    @Override
    public Collection<Vehicle> findAll() {
        return query(SELECT + " ORDER BY c.car_id");
    }

    @Override
    public Collection<Vehicle> findAvailable() {
        return query(SELECT + " WHERE c.status = 'available' ORDER BY c.car_id");
    }

    @Override
    public Vehicle save(Vehicle v) {
        String sql = "UPDATE dryve.car SET status = ?, lat = ?, lon = ?, fuel_level = ?, last_seen_at = now() "
                + "WHERE car_id = ?";
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, v.status().name().toLowerCase());
            ps.setDouble(2, v.location().lat());
            ps.setDouble(3, v.location().lon());
            ps.setInt(4, v.energyLevel());
            ps.setLong(5, v.id());
            ps.executeUpdate();
            return v;
        } catch (SQLException e) {
            throw new DataAccessException("не удалось сохранить автомобиль " + v.id(), e);
        }
    }

    private List<Vehicle> query(String sql, Object... params) {
        try (Connection conn = dataSource.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<Vehicle> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(map(rs));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DataAccessException("ошибка чтения автомобилей", e);
        }
    }

    static Vehicle map(ResultSet rs) throws SQLException {
        long id = rs.getLong("car_id");
        String plate = rs.getString("plate");
        String model = rs.getString("model");
        CarClass carClass = CarClass.fromCode(rs.getString("car_class"));
        VehicleStatus status = VehicleStatus.fromCode(rs.getString("status"));
        GeoPoint point = new GeoPoint(rs.getDouble("lat"), rs.getDouble("lon"));
        int energy = rs.getInt("fuel_level");
        if ("electric".equals(rs.getString("fuel_type"))) {
            return new ElectricCar(id, plate, model, carClass, point, status, energy, 400);
        }
        return new FuelCar(id, plate, model, carClass, point, status, energy, 50);
    }
}
