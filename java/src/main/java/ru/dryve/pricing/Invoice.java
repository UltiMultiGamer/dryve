package ru.dryve.pricing;

import ru.dryve.domain.Money;

/** Итоговый счёт за поездку. */
public record Invoice(Tariff tariff, Money base, Money zoneFee) {

    public Money total() {
        return base.plus(zoneFee);
    }
}
