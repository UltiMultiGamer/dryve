package ru.dryve.pricing;

import java.math.BigDecimal;
import java.util.Objects;
import ru.dryve.domain.CarClass;

/**
 * Общая часть тарифов: цены минуты движения и ожидания, бесплатное бронирование.
 * Шаблонный метод {@link #reserveCost} используется всеми наследниками.
 */
public abstract class AbstractTariff implements Tariff {

    private final long id;
    private final String name;
    private final CarClass carClass;
    protected final BigDecimal drivePerMin;
    protected final BigDecimal parkPerMin;
    private final int freeReserveMinutes;

    protected AbstractTariff(long id, String name, CarClass carClass, BigDecimal drivePerMin,
                             BigDecimal parkPerMin, int freeReserveMinutes) {
        if (drivePerMin.signum() < 0 || parkPerMin.signum() < 0) {
            throw new IllegalArgumentException("цена минуты не может быть отрицательной");
        }
        this.id = id;
        this.name = Objects.requireNonNull(name);
        this.carClass = carClass;
        this.drivePerMin = drivePerMin;
        this.parkPerMin = parkPerMin;
        this.freeReserveMinutes = freeReserveMinutes;
    }

    /** Стоимость платного ожидания до начала поездки (по цене минуты парковки). */
    protected BigDecimal reserveCost(int paidMinutes, BigDecimal surge) {
        return parkPerMin.multiply(BigDecimal.valueOf(paidMinutes)).multiply(surge);
    }

    protected static BigDecimal minutes(int value) {
        return BigDecimal.valueOf(value);
    }

    @Override public long id() { return id; }
    @Override public String name() { return name; }
    @Override public int freeReserveMinutes() { return freeReserveMinutes; }
    public CarClass carClass() { return carClass; }

    @Override
    public String toString() {
        return name + " #" + id;
    }
}
