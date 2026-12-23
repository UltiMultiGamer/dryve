package ru.dryve.domain;

import java.util.Objects;

/**
 * Абстрактный автомобиль автопарка.
 * Общие данные и поведение вынесены сюда; способ хранения энергии
 * (бак или батарея) определяют наследники.
 */
public abstract class Vehicle implements Locatable {

    private final long id;
    private final String plate;
    private final String model;
    private final CarClass carClass;
    private GeoPoint location;
    private VehicleStatus status;

    protected Vehicle(long id, String plate, String model, CarClass carClass, GeoPoint location, VehicleStatus status) {
        this.id = id;
        this.plate = Objects.requireNonNull(plate);
        this.model = Objects.requireNonNull(model);
        this.carClass = Objects.requireNonNull(carClass);
        this.location = Objects.requireNonNull(location);
        this.status = Objects.requireNonNull(status);
    }

    /** Уровень энергии (топливо или заряд), %. */
    public abstract int energyLevel();

    /** Запас хода, км. */
    public abstract double rangeKm();

    /** Порог, ниже которого автомобиль отправляется на заправку/зарядку, %. */
    protected abstract int serviceThreshold();

    public boolean needsEnergyService() {
        return energyLevel() < serviceThreshold();
    }

    public boolean isAvailable() {
        return status == VehicleStatus.AVAILABLE;
    }

    public void moveTo(GeoPoint newLocation) {
        this.location = Objects.requireNonNull(newLocation);
    }

    public void changeStatus(VehicleStatus newStatus) {
        this.status = Objects.requireNonNull(newStatus);
    }

    public long id() { return id; }
    public String plate() { return plate; }
    public String model() { return model; }
    public CarClass carClass() { return carClass; }
    public VehicleStatus status() { return status; }

    @Override
    public GeoPoint location() { return location; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Vehicle v && v.id == id;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(id);
    }

    @Override
    public String toString() {
        return "%s #%d %s (%s, %d%%)".formatted(getClass().getSimpleName(), id, model, plate, energyLevel());
    }
}
