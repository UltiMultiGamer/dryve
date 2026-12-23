import itertools
from decimal import Decimal

from dryve_core import reports, service

DEPOT = (55.75, 37.60)


def car(car_id, lat, lon, fuel, status="available"):
    return {"car_id": car_id, "lat": lat, "lon": lon, "fuel_level": fuel, "status": status}


FLEET = [
    car(1, 55.76, 37.62, 8),
    car(2, 55.70, 37.55, 40),
    car(3, 55.80, 37.70, 18),
    car(4, 55.74, 37.58, 12),
    car(5, 55.78, 37.64, 22, status="in_trip"),
    car(6, 55.72, 37.66, 24),
]


def test_refuel_priority_bounds():
    assert [service.refuel_priority(x) for x in (0, 9, 10, 14, 15, 19, 20, 30)] == [1, 1, 2, 2, 3, 3, 4, 4]


def test_select_cars_for_refuel():
    tasks = service.select_cars_for_refuel(FLEET, threshold=25)
    assert [t["car_id"] for t in tasks] == [1, 4, 3, 6]


def test_nearest_neighbor_visits_every_point_once():
    tasks = service.select_cars_for_refuel(FLEET)
    order = service.nearest_neighbor_route(DEPOT, tasks)
    assert sorted(order) == list(range(len(tasks)))


def test_two_opt_never_worse_and_close_to_optimal():
    tasks = service.select_cars_for_refuel(FLEET)
    greedy = service.nearest_neighbor_route(DEPOT, tasks)
    improved = service.two_opt(DEPOT, tasks, greedy)
    greedy_len = service.route_length(DEPOT, tasks, greedy)
    improved_len = service.route_length(DEPOT, tasks, improved)
    optimal = min(service.route_length(DEPOT, tasks, list(p)) for p in itertools.permutations(range(len(tasks))))
    assert improved_len <= greedy_len + 1e-9
    assert improved_len <= optimal * 1.05


def test_plan_empty_and_limited():
    assert service.plan_refuel_route(DEPOT, [car(1, 55.7, 37.6, 90)]) == {"stops": [], "length_km": 0}
    plan = service.plan_refuel_route(DEPOT, FLEET, max_stops=2)
    assert {s["car_id"] for s in plan["stops"]} == {1, 4}


TRIPS = [
    {"status": "finished", "car_class": "economy", "cost": "178.50", "drive_min": 15, "park_min": 0},
    {"status": "finished", "car_class": "economy", "cost": "685.00", "drive_min": 50, "park_min": 20},
    {"status": "finished", "car_class": "comfort", "cost": "1690.00", "drive_min": 170, "park_min": 10},
    {"status": "cancelled", "car_class": "comfort", "cost": "0", "drive_min": 0, "park_min": 0},
]


def test_revenue_by_class():
    result = reports.revenue_by_class(TRIPS)
    assert result["economy"] == {"trips": 2, "revenue": Decimal("863.50"), "avg_check": Decimal("431.75")}
    assert result["comfort"]["trips"] == 1


def test_fleet_utilization():
    # 265 оплаченных минут на 2 машины за сутки
    assert reports.fleet_utilization(TRIPS, 2, 1440) == round(265 / 2880, 4)
    assert reports.fleet_utilization(TRIPS, 0, 1440) == 0.0


def test_demo_scenario_runs(capsys):
    from dryve_core.__main__ import main

    main()
    out = capsys.readouterr().out
    assert "Оптимальный тариф" in out and "Маршрут заправщика" in out
