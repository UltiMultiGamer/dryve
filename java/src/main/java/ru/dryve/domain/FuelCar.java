package ru.dryve.domain;

/** Автомобиль с двигателем внутреннего сгорания. */
public class FuelCar extends Vehicle {

    private static final double LITERS_PER_100_KM = 8.0;
    private final int tankLiters;
    private int fuelLevel;

    public FuelCar(long id, String plate, String model, CarClass carClass, GeoPoint location,
                   VehicleStatus status, int fuelLevel, int tankLiters) {
        super(id, plate, model, carClass, location, status);
        setFuelLevel(fuelLevel);
        this.tankLiters = tankLiters;
    }

    public final void setFuelLevel(int percent) {
        if (percent < 0 || percent > 100) {
            throw new IllegalArgumentException("уровень топлива должен быть 0..100");
        }
        this.fuelLevel = percent;
    }

    @Override
    public int energyLevel() {
        return fuelLevel;
    }

    @Override
    public double rangeKm() {
        return tankLiters * fuelLevel / 100.0 / LITERS_PER_100_KM * 100;
    }

    @Override
    protected int serviceThreshold() {
        return 25;
    }
}
