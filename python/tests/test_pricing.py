import json
from decimal import Decimal
from pathlib import Path

import pytest

from dryve_core import pricing

CASES_FILE = Path(__file__).resolve().parents[2] / "testdata" / "pricing_cases.json"
DATA = json.loads(CASES_FILE.read_text(encoding="utf-8"))
TARIFFS = {t["tariff_id"]: t for t in DATA["tariffs"]}


@pytest.mark.parametrize("case", DATA["cases"], ids=[c["name"] for c in DATA["cases"]])
def test_cost_matches_shared_cases(case):
    for tariff_id, expected in case["expected"].items():
        cost = pricing.tariff_cost(TARIFFS[int(tariff_id)], case["usage"], case["surge"])
        assert cost == Decimal(expected), (case["name"], tariff_id)


@pytest.mark.parametrize("case", DATA["cases"], ids=[c["name"] for c in DATA["cases"]])
def test_best_tariff_matches_shared_cases(case):
    best, cost = pricing.choose_best_tariff(DATA["tariffs"], case["usage"], case["surge"])
    assert best["tariff_id"] == case["best"]
    assert cost == Decimal(case["expected"][str(case["best"])])


def test_choose_best_tariff_empty_list():
    assert pricing.choose_best_tariff([], {"reserve_paid_min": 0, "drive_min": 1,
                                           "park_min": 0, "distance_km": 1}) == (None, None)


def test_tie_is_resolved_by_lowest_id():
    a = dict(TARIFFS[1], tariff_id=7)
    b = dict(TARIFFS[1], tariff_id=5)
    best, _ = pricing.choose_best_tariff([a, b], {"reserve_paid_min": 0, "drive_min": 10,
                                                  "park_min": 0, "distance_km": 2})
    assert best["tariff_id"] == 5


def test_invoice_adds_zone_fee():
    usage = {"reserve_paid_min": 0, "drive_min": 15, "park_min": 0, "distance_km": 6}
    invoice = pricing.trip_invoice(TARIFFS[1], usage, zone_fee=300)
    assert invoice["base"] == Decimal("178.50")
    assert invoice["zone_fee"] == Decimal("300.00")
    assert invoice["total"] == Decimal("478.50")


def test_unknown_tariff_kind_raises():
    with pytest.raises(ValueError):
        pricing.tariff_cost(dict(TARIFFS[1], kind="weekly"), DATA["cases"][0]["usage"])


def test_money_rounds_half_up():
    assert pricing.money("0.125") == Decimal("0.13")
    assert pricing.money(0.1 + 0.2) == Decimal("0.30")


@pytest.mark.parametrize("total,free,expected", [(0, 20, 0), (20, 20, 0), (21, 20, 1), (35, 20, 15)])
def test_paid_reserve_minutes(total, free, expected):
    assert pricing.paid_reserve_minutes(total, free) == expected


@pytest.mark.parametrize("cars,requests,expected", [
    (10, 5, 1.0), (10, 10, 1.0), (10, 12, 1.1), (10, 16, 1.2), (10, 100, 2.0), (0, 3, 2.0),
])
def test_surge_coefficient(cars, requests, expected):
    assert pricing.surge_coefficient(cars, requests) == expected
