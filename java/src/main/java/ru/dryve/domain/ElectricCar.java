package ru.dryve.domain;

/** Электромобиль: заряжается дольше, поэтому порог обслуживания выше. */
public class ElectricCar extends Vehicle {

    private final double fullRangeKm;
    private int batteryLevel;

    public ElectricCar(long id, String plate, String model, CarClass carClass, GeoPoint location,
                       VehicleStatus status, int batteryLevel, double fullRangeKm) {
        super(id, plate, model, carClass, location, status);
        if (batteryLevel < 0 || batteryLevel > 100) {
            throw new IllegalArgumentException("уровень заряда должен быть 0..100");
        }
        this.batteryLevel = batteryLevel;
        this.fullRangeKm = fullRangeKm;
    }

    public void charge(int percent) {
        batteryLevel = Math.min(100, batteryLevel + Math.max(0, percent));
    }

    @Override
    public int energyLevel() {
        return batteryLevel;
    }

    @Override
    public double rangeKm() {
        return fullRangeKm * batteryLevel / 100.0;
    }

    @Override
    protected int serviceThreshold() {
        return 30;
    }
}
