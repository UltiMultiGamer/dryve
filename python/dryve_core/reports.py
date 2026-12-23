"""Аналитика автопарка: загрузка и выручка."""

from decimal import Decimal

from .pricing import money


def fleet_utilization(trips, car_count, period_minutes):
    """Коэффициент использования парка: доля оплаченного времени. O(n).

    U = Σ (Tд + Tо) / (N · Tпериода)
    """
    if car_count <= 0 or period_minutes <= 0:
        return 0.0
    used = sum(t["drive_min"] + t["park_min"] for t in trips if t["status"] == "finished")
    return round(used / (car_count * period_minutes), 4)


def revenue_by_class(trips):
    """Выручка, число поездок и средний чек по классам автомобилей. O(n)."""
    totals = {}
    for trip in trips:
        if trip["status"] != "finished":
            continue
        row = totals.setdefault(trip["car_class"], {"trips": 0, "revenue": Decimal("0")})
        row["trips"] += 1
        row["revenue"] += Decimal(str(trip["cost"]))
    for row in totals.values():
        row["revenue"] = money(row["revenue"])
        row["avg_check"] = money(row["revenue"] / row["trips"])
    return totals
