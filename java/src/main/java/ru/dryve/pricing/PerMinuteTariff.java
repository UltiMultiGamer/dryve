package ru.dryve.pricing;

import java.math.BigDecimal;
import ru.dryve.domain.CarClass;
import ru.dryve.domain.Money;
import ru.dryve.domain.Usage;

/** Поминутный тариф: C = (Tр·Pп + Tд·Pд + Tо·Pп) · k. */
public class PerMinuteTariff extends AbstractTariff {

    public PerMinuteTariff(long id, String name, CarClass carClass, BigDecimal drivePerMin,
                           BigDecimal parkPerMin, int freeReserveMinutes) {
        super(id, name, carClass, drivePerMin, parkPerMin, freeReserveMinutes);
    }

    @Override
    public Money cost(Usage usage, BigDecimal surge) {
        BigDecimal drive = drivePerMin.multiply(minutes(usage.driveMin())).multiply(surge);
        BigDecimal park = parkPerMin.multiply(minutes(usage.parkMin())).multiply(surge);
        return Money.of(drive.add(park).add(reserveCost(usage.reservePaidMin(), surge)));
    }
}
