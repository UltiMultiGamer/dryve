"""Демонстрационный сценарий: python -m dryve_core"""

from datetime import date, datetime, timedelta

from . import eligibility, geo, pricing, search, service, trip_flow

MOSCOW_TARIFFS = [
    {"tariff_id": 1, "kind": "minute", "name": "Поминутный", "drive_per_min": "11.90", "park_per_min": "4.50",
     "free_reserve_min": 20, "overrun_per_km": "0"},
    {"tariff_id": 3, "kind": "package", "name": "3 часа", "drive_per_min": "11.90", "park_per_min": "4.50",
     "free_reserve_min": 20, "package_minutes": 180, "package_price": "1690", "km_included": 70,
     "overrun_per_km": "12"},
]
MKAD = [(55.911, 37.588), (55.887, 37.727), (55.819, 37.838), (55.712, 37.842), (55.622, 37.770),
        (55.574, 37.597), (55.610, 37.471), (55.690, 37.411), (55.789, 37.372), (55.868, 37.420)]
ZONES = [{"zone_id": 1, "kind": "finish", "finish_fee": 0, "polygon": MKAD}]
CARS = [
    {"car_id": 1, "lat": 55.7600, "lon": 37.6250, "status": "available", "car_class": "economy", "fuel_level": 70},
    {"car_id": 2, "lat": 55.7540, "lon": 37.6100, "status": "available", "car_class": "comfort", "fuel_level": 12},
    {"car_id": 3, "lat": 55.7700, "lon": 37.5900, "status": "in_trip", "car_class": "economy", "fuel_level": 55},
]


def main():
    me = (55.7558, 37.6173)
    customer = {"verification": "verified", "birth_date": date(2003, 4, 2),
                "license_issued_at": date(2022, 7, 1), "rating": 4.9}
    print("1. Допуск водителя:", eligibility.check_driver(customer, date.today()))

    print("2. Ближайшие свободные автомобили:")
    for distance, car in search.find_nearest_cars(CARS, *me, radius_km=2):
        print("   #%d %s, %.2f км, ~%d мин пешком" % (car["car_id"], car["car_class"], distance,
                                                     search.walking_minutes(distance)))

    t0 = datetime(2026, 11, 20, 9, 0)
    events = [{"kind": "reserve", "at": t0}, {"kind": "start", "at": t0 + timedelta(minutes=23)},
              {"kind": "park", "at": t0 + timedelta(minutes=61)},
              {"kind": "resume", "at": t0 + timedelta(minutes=75)},
              {"kind": "finish", "at": t0 + timedelta(minutes=98)}]
    usage = trip_flow.usage_from_events(events)
    usage["distance_km"] = 31.4
    print("3. Минуты по журналу событий:", usage)

    allowed, zone, fee = geo.check_finish_allowed(55.7300, 37.6000, ZONES)
    print("4. Завершение разрешено:", allowed, "зона:", zone and zone["zone_id"], "сбор:", fee)
    print("5. Счёт:", pricing.trip_invoice(MOSCOW_TARIFFS[0], usage, surge=1.1, zone_fee=fee))
    best, cost = pricing.choose_best_tariff(MOSCOW_TARIFFS, usage, surge=1.1)
    print("6. Оптимальный тариф:", best["name"], cost)
    plan = service.plan_refuel_route((55.75, 37.60), CARS, threshold=25)
    print("7. Маршрут заправщика:", [s["car_id"] for s in plan["stops"]], plan["length_km"], "км")


if __name__ == "__main__":
    main()
