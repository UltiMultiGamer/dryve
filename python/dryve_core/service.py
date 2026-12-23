"""Обслуживание автопарка: отбор машин на заправку и построение маршрута заправщика."""

from .geo import haversine_km


def refuel_priority(fuel_level):
    """Приоритет задачи заправки: 1 — срочно, 5 — планово. O(1)."""
    if fuel_level < 10:
        return 1
    if fuel_level < 15:
        return 2
    if fuel_level < 20:
        return 3
    return 4


def select_cars_for_refuel(cars, threshold=25):
    """Отобрать свободные машины с уровнем топлива ниже порога. O(n log n).

    Результат упорядочен по приоритету, затем по уровню топлива.
    """
    tasks = []
    for car in cars:
        if car["status"] in ("available", "service") and car["fuel_level"] < threshold:
            tasks.append({"car_id": car["car_id"], "lat": car["lat"], "lon": car["lon"],
                          "fuel_level": car["fuel_level"],
                          "priority": refuel_priority(car["fuel_level"])})
    tasks.sort(key=lambda t: (t["priority"], t["fuel_level"], t["car_id"]))
    return tasks


def route_length(start, points, order):
    """Длина маршрута start -> points[order[0]] -> ... , км. O(n)."""
    total = 0.0
    lat, lon = start
    for index in order:
        p = points[index]
        total += haversine_km(lat, lon, p["lat"], p["lon"])
        lat, lon = p["lat"], p["lon"]
    return total


def nearest_neighbor_route(start, points):
    """Жадный маршрут «ближайший сосед». O(n²).

    На каждом шаге выбирается ближайшая непосещённая точка.
    """
    remaining = list(range(len(points)))
    order = []
    lat, lon = start
    while remaining:
        best_pos = 0
        best_dist = None
        for pos, index in enumerate(remaining):
            d = haversine_km(lat, lon, points[index]["lat"], points[index]["lon"])
            if best_dist is None or d < best_dist:
                best_pos, best_dist = pos, d
        index = remaining.pop(best_pos)
        order.append(index)
        lat, lon = points[index]["lat"], points[index]["lon"]
    return order


def two_opt(start, points, order, max_passes=50):
    """Улучшение маршрута перестановкой 2-opt. O(n²) на проход.

    Маршрут открытый: начинается в точке start и заканчивается в последней
    точке. Разворот участка [i..j] меняет только два ребра:
    (prev_i, i) -> (prev_i, j) и (j, next_j) -> (i, next_j),
    поэтому выигрыш вычисляется за O(1) без пересчёта всей длины.
    """
    route = list(order)
    n = len(route)

    def coord(pos):
        if pos < 0:
            return start
        p = points[route[pos]]
        return p["lat"], p["lon"]

    def dist(a, b):
        return haversine_km(a[0], a[1], b[0], b[1])

    for _ in range(max_passes):
        improved = False
        for i in range(n - 1):
            for j in range(i + 1, n):
                a, b, c = coord(i - 1), coord(i), coord(j)
                delta = dist(a, c) - dist(a, b)
                if j + 1 < n:
                    d = coord(j + 1)
                    delta += dist(b, d) - dist(c, d)
                if delta < -1e-9:
                    route[i:j + 1] = route[i:j + 1][::-1]
                    improved = True
        if not improved:
            break
    return route


def plan_refuel_route(depot, cars, threshold=25, max_stops=None):
    """Полный план объезда: отбор, маршрут, улучшение. Возвращает словарь плана."""
    tasks = select_cars_for_refuel(cars, threshold)
    if max_stops is not None:
        tasks = tasks[:max_stops]
    order = two_opt(depot, tasks, nearest_neighbor_route(depot, tasks))
    return {
        "stops": [tasks[i] for i in order],
        "length_km": round(route_length(depot, tasks, order), 2),
    }
