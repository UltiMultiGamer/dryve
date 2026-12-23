"""Тарификация поездки и подбор оптимального тарифа.

Деньги считаются в Decimal с округлением до копеек (ROUND_HALF_UP),
чтобы исключить ошибки двоичной арифметики с плавающей точкой.

Тариф — словарь:
    {"tariff_id", "kind": "minute"|"package", "name",
     "drive_per_min", "park_per_min", "free_reserve_min",
     "package_minutes", "package_price", "km_included", "overrun_per_km"}
Использование (usage) — словарь:
    {"reserve_paid_min", "drive_min", "park_min", "distance_km"}
"""

from decimal import ROUND_HALF_UP, Decimal

KOPECK = Decimal("0.01")


def money(value):
    """Привести значение к Decimal с точностью до копейки."""
    return Decimal(str(value)).quantize(KOPECK, rounding=ROUND_HALF_UP)


def paid_reserve_minutes(reserve_total_min, free_reserve_min):
    """Платные минуты ожидания: всё, что сверх бесплатного бронирования. O(1)."""
    return max(0, reserve_total_min - free_reserve_min)


def minute_tariff_cost(tariff, usage, surge=1):
    """Стоимость по поминутному тарифу. O(1).

    C = (Tр·Pп + Tд·Pд + Tо·Pп) · k
    Tр — платные минуты бронирования, Tд — минуты в движении, Tо — минуты
    ожидания (парковки), Pд/Pп — цены минуты, k — коэффициент спроса.
    """
    drive = Decimal(str(tariff["drive_per_min"]))
    park = Decimal(str(tariff["park_per_min"]))
    k = Decimal(str(surge))
    base = (usage["reserve_paid_min"] * park + usage["drive_min"] * drive + usage["park_min"] * park)
    return money(base * k)


def package_tariff_cost(tariff, usage, surge=1):
    """Стоимость по пакетному тарифу. O(1).

    C = Цпак + max(0, Tд + Tо − Tпак)·Pд·k + max(0, S − Sвкл)·Pкм + Tр·Pп·k
    Цена пакета фиксирована и коэффициентом спроса не увеличивается.
    """
    k = Decimal(str(surge))
    drive = Decimal(str(tariff["drive_per_min"]))
    park = Decimal(str(tariff["park_per_min"]))
    used_min = usage["drive_min"] + usage["park_min"]
    overtime_min = max(0, used_min - tariff["package_minutes"])
    overrun_km = max(Decimal("0"), Decimal(str(usage["distance_km"])) - tariff["km_included"])
    cost = (
        Decimal(str(tariff["package_price"]))
        + overtime_min * drive * k
        + overrun_km * Decimal(str(tariff["overrun_per_km"]))
        + usage["reserve_paid_min"] * park * k
    )
    return money(cost)


def tariff_cost(tariff, usage, surge=1):
    """Стоимость поездки по указанному тарифу (диспетчеризация по виду)."""
    if tariff["kind"] == "minute":
        return minute_tariff_cost(tariff, usage, surge)
    if tariff["kind"] == "package":
        return package_tariff_cost(tariff, usage, surge)
    raise ValueError("неизвестный вид тарифа: " + str(tariff["kind"]))


def trip_invoice(tariff, usage, surge=1, zone_fee=0):
    """Итоговый счёт: стоимость по тарифу + сбор за зону завершения."""
    base = tariff_cost(tariff, usage, surge)
    fee = money(zone_fee)
    return {
        "tariff_id": tariff["tariff_id"],
        "tariff_name": tariff["name"],
        "base": base,
        "zone_fee": fee,
        "total": money(base + fee),
    }


def choose_best_tariff(tariffs, usage, surge=1):
    """Подобрать тариф с минимальной стоимостью для заданного сценария поездки.

    Полный перебор T тарифов — O(T). При равной цене выбирается тариф
    с меньшим идентификатором (детерминированность).
    Возвращает (тариф, стоимость) или (None, None) при пустом списке.
    """
    best_tariff = None
    best_cost = None
    for tariff in tariffs:
        cost = tariff_cost(tariff, usage, surge)
        if (best_cost is None or cost < best_cost
                or (cost == best_cost and tariff["tariff_id"] < best_tariff["tariff_id"])):
            best_tariff, best_cost = tariff, cost
    return best_tariff, best_cost


def surge_coefficient(available_cars, active_requests, base=1.0, step=0.1, cap=2.0):
    """Коэффициент спроса по отношению заявок к свободным машинам. O(1).

    При отношении ≤ 1 коэффициент равен базовому; каждые 0,5 сверх единицы
    добавляют `step`; результат ограничен сверху `cap`.
    """
    if available_cars <= 0:
        return cap
    ratio = active_requests / available_cars
    if ratio <= 1:
        return base
    steps = int((ratio - 1) / 0.5) + 1
    return round(min(cap, base + steps * step), 2)
