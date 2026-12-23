package ru.dryve.pricing;

import java.math.BigDecimal;
import ru.dryve.domain.Money;
import ru.dryve.domain.Usage;

/**
 * Тариф: правило расчёта стоимости поездки.
 * Новые виды тарифов (подписка, ночной и т.д.) добавляются реализацией интерфейса
 * без изменения клиентского кода (принцип открытости/закрытости).
 */
public interface Tariff {

    long id();

    String name();

    int freeReserveMinutes();

    /** Стоимость поездки с учётом коэффициента спроса. */
    Money cost(Usage usage, BigDecimal surge);

    default Money cost(Usage usage) {
        return cost(usage, BigDecimal.ONE);
    }
}
