"""Эмпирическая проверка оценок вычислительной сложности.

Запуск: python bench.py  — печатает таблицу «размер входа / время» в формате CSV.
"""

import random
import time

from dryve_core import geo, search, service

random.seed(42)


def random_car(i):
    return {"car_id": i, "lat": 55.75 + random.uniform(-0.15, 0.15), "lon": 37.62 + random.uniform(-0.25, 0.25),
            "status": "available" if random.random() < 0.8 else "in_trip",
            "car_class": random.choice(["economy", "comfort", "premium"]), "fuel_level": random.randint(5, 100)}


def timed(fn, repeat=5):
    best = None
    for _ in range(repeat):
        start = time.perf_counter()
        fn()
        elapsed = time.perf_counter() - start
        best = elapsed if best is None else min(best, elapsed)
    return best * 1000


def main():
    print("algorithm,n,ms")
    for n in (1_000, 10_000, 50_000, 100_000):
        cars = [random_car(i) for i in range(n)]
        ms = timed(lambda cars=cars: search.find_nearest_cars(cars, 55.75, 37.62, radius_km=5, limit=10))
        print("find_nearest_cars,%d,%.2f" % (n, ms))
    for v in (10, 100, 1_000, 10_000):
        poly = [(55.75 + 0.1 * random.random(), 37.6 + 0.1 * random.random()) for _ in range(v)]
        print("point_in_polygon,%d,%.4f" % (v, timed(lambda poly=poly: geo.point_in_polygon(55.8, 37.65, poly))))
    for n in (10, 20, 40, 80):
        pts = [{"lat": 55.75 + random.uniform(-0.1, 0.1), "lon": 37.62 + random.uniform(-0.2, 0.2)} for _ in range(n)]
        ms_nn = timed(lambda pts=pts: service.nearest_neighbor_route((55.75, 37.62), pts))
        order = service.nearest_neighbor_route((55.75, 37.62), pts)
        ms_2opt = timed(lambda pts=pts, order=order: service.two_opt((55.75, 37.62), pts, order), repeat=1)
        print("nearest_neighbor_route,%d,%.2f" % (n, ms_nn))
        print("two_opt,%d,%.2f" % (n, ms_2opt))


if __name__ == "__main__":
    main()
