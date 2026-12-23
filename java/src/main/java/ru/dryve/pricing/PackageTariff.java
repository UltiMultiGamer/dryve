package ru.dryve.pricing;

import java.math.BigDecimal;
import ru.dryve.domain.CarClass;
import ru.dryve.domain.Money;
import ru.dryve.domain.Usage;

/**
 * Пакетный тариф (час, три часа, сутки):
 * C = Цпак + max(0, Tд+Tо−Tпак)·Pд·k + max(0, S−Sвкл)·Pкм + Tр·Pп·k.
 * Цена пакета фиксирована и не умножается на коэффициент спроса.
 */
public class PackageTariff extends AbstractTariff {

    private final int packageMinutes;
    private final BigDecimal packagePrice;
    private final int kmIncluded;
    private final BigDecimal overrunPerKm;

    public PackageTariff(long id, String name, CarClass carClass, BigDecimal drivePerMin, BigDecimal parkPerMin,
                         int freeReserveMinutes, int packageMinutes, BigDecimal packagePrice, int kmIncluded,
                         BigDecimal overrunPerKm) {
        super(id, name, carClass, drivePerMin, parkPerMin, freeReserveMinutes);
        if (packageMinutes <= 0 || kmIncluded < 0) {
            throw new IllegalArgumentException("некорректные параметры пакета");
        }
        this.packageMinutes = packageMinutes;
        this.packagePrice = packagePrice;
        this.kmIncluded = kmIncluded;
        this.overrunPerKm = overrunPerKm;
    }

    @Override
    public Money cost(Usage usage, BigDecimal surge) {
        int overtime = Math.max(0, usage.rentedMinutes() - packageMinutes);
        BigDecimal overrunKm = BigDecimal.valueOf(usage.distanceKm()).subtract(BigDecimal.valueOf(kmIncluded))
                .max(BigDecimal.ZERO);
        BigDecimal total = packagePrice
                .add(drivePerMin.multiply(minutes(overtime)).multiply(surge))
                .add(overrunKm.multiply(overrunPerKm))
                .add(reserveCost(usage.reservePaidMin(), surge));
        return Money.of(total);
    }

    public int packageMinutes() { return packageMinutes; }
    public int kmIncluded() { return kmIncluded; }
}
