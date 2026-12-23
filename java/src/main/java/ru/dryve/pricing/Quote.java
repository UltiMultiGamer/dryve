package ru.dryve.pricing;

import ru.dryve.domain.Money;

/** Расчёт стоимости по конкретному тарифу. */
public record Quote(Tariff tariff, Money cost) { }
