import pytest

from dryve_core import geo, search

SQUARE = [(0.0, 0.0), (0.0, 10.0), (10.0, 10.0), (10.0, 0.0)]
# Невыпуклый многоугольник «П»
U_SHAPE = [(0, 0), (0, 3), (3, 3), (3, 2), (1, 2), (1, 1), (3, 1), (3, 0)]

KREMLIN = (55.7520, 37.6175)
RED_SQUARE = (55.7539, 37.6208)


def test_haversine_zero_distance():
    assert geo.haversine_km(*KREMLIN, *KREMLIN) == 0


def test_haversine_known_distance_moscow_spb():
    # Москва — Санкт-Петербург по прямой около 634 км
    assert geo.haversine_km(55.7558, 37.6173, 59.9386, 30.3141) == pytest.approx(634, abs=3)


def test_haversine_is_symmetric():
    assert geo.haversine_km(*KREMLIN, *RED_SQUARE) == pytest.approx(geo.haversine_km(*RED_SQUARE, *KREMLIN))


@pytest.mark.parametrize("point,expected", [
    ((5, 5), True), ((0, 5), True), ((10, 10), True), ((11, 5), False), ((-1, -1), False),
])
def test_point_in_square(point, expected):
    assert geo.point_in_polygon(*point, SQUARE) is expected


@pytest.mark.parametrize("point,expected", [((0.5, 1.5), True), ((2, 1.5), False), ((2, 0.5), True), ((2, 2.5), True)])
def test_point_in_concave_polygon(point, expected):
    assert geo.point_in_polygon(*point, U_SHAPE) is expected


def test_polygon_needs_three_vertices():
    with pytest.raises(ValueError):
        geo.point_in_polygon(0, 0, [(0, 0), (1, 1)])


ZONES = [
    {"zone_id": 1, "kind": "finish", "finish_fee": 0, "polygon": SQUARE},
    {"zone_id": 2, "kind": "forbidden", "finish_fee": 0, "polygon": [(4, 4), (4, 6), (6, 6), (6, 4)]},
    {"zone_id": 3, "kind": "paid", "finish_fee": 300, "polygon": [(8, 8), (8, 12), (12, 12), (12, 8)]},
]


def test_find_zone_prefers_forbidden():
    assert geo.find_zone(5, 5, ZONES)["zone_id"] == 2


def test_finish_rules():
    assert geo.check_finish_allowed(1, 1, ZONES) == (True, ZONES[0], 0)
    assert geo.check_finish_allowed(5, 5, ZONES)[0] is False
    allowed, zone, fee = geo.check_finish_allowed(9, 9, ZONES)
    assert allowed and zone["zone_id"] == 3 and fee == 300
    assert geo.check_finish_allowed(20, 20, ZONES) == (False, None, 0)


def make_car(car_id, lat, lon, status="available", car_class="economy", fuel=80):
    return {"car_id": car_id, "lat": lat, "lon": lon, "status": status, "car_class": car_class, "fuel_level": fuel}


CARS = [
    make_car(1, 55.7530, 37.6200),               # ~0.25 км
    make_car(2, 55.7600, 37.6300),               # ~1.0 км
    make_car(3, 55.7525, 37.6180, status="in_trip"),
    make_car(4, 55.7700, 37.6500, car_class="comfort"),
    make_car(5, 55.7521, 37.6176, fuel=10),
    make_car(6, 55.9000, 37.9000),               # далеко
]


def test_nearest_cars_sorted_and_filtered():
    result = search.find_nearest_cars(CARS, *KREMLIN, radius_km=5, limit=10, min_fuel=20)
    assert [car["car_id"] for _, car in result] == [1, 2, 4]
    distances = [d for d, _ in result]
    assert distances == sorted(distances)


def test_nearest_cars_class_and_limit():
    assert [c["car_id"] for _, c in search.find_nearest_cars(CARS, *KREMLIN, limit=1)] == [5]
    only_comfort = search.find_nearest_cars(CARS, *KREMLIN, radius_km=5, car_class="comfort")
    assert [c["car_id"] for _, c in only_comfort] == [4]


def test_nearest_cars_empty_cases():
    assert search.find_nearest_cars([], *KREMLIN) == []
    assert search.find_nearest_cars(CARS, *KREMLIN, limit=0) == []
    assert search.find_nearest_cars(CARS, *KREMLIN, radius_km=0.001) == []


def test_walking_minutes():
    assert search.walking_minutes(0.01) == 1
    assert search.walking_minutes(0.75) == 10
