"""Геометрические алгоритмы: расстояние на сфере и принадлежность точки зоне.

Процедурная реализация: только функции и встроенные структуры данных.
Точка задаётся парой (lat, lon) в градусах, многоугольник — списком вершин.
"""

import math

EARTH_RADIUS_KM = 6371.0088

# Приоритет зон при пересечении: запрет важнее платной, платная важнее обычной
ZONE_PRIORITY = {"forbidden": 0, "paid": 1, "finish": 2}


def haversine_km(lat1, lon1, lat2, lon2):
    """Расстояние по дуге большого круга (формула гаверсинусов), км. O(1)."""
    phi1 = math.radians(lat1)
    phi2 = math.radians(lat2)
    d_phi = math.radians(lat2 - lat1)
    d_lambda = math.radians(lon2 - lon1)
    a = math.sin(d_phi / 2) ** 2 + math.cos(phi1) * math.cos(phi2) * math.sin(d_lambda / 2) ** 2
    return 2 * EARTH_RADIUS_KM * math.asin(math.sqrt(a))


def point_in_polygon(lat, lon, polygon):
    """Проверка принадлежности точки многоугольнику методом трассировки луча.

    Из точки выпускается горизонтальный луч, считается число пересечений
    с рёбрами. Нечётное число — точка внутри. Сложность O(V), V — число вершин.
    Точки на границе считаются внутренними.
    """
    n = len(polygon)
    if n < 3:
        raise ValueError("многоугольник должен содержать не менее трёх вершин")
    inside = False
    j = n - 1
    for i in range(n):
        yi, xi = polygon[i]
        yj, xj = polygon[j]
        if _on_segment(lat, lon, yi, xi, yj, xj):
            return True
        if (yi > lat) != (yj > lat):
            x_cross = (xj - xi) * (lat - yi) / (yj - yi) + xi
            if lon < x_cross:
                inside = not inside
        j = i
    return inside


def _on_segment(py, px, ay, ax, by, bx, eps=1e-12):
    cross = (bx - ax) * (py - ay) - (by - ay) * (px - ax)
    if abs(cross) > eps:
        return False
    return min(ax, bx) - eps <= px <= max(ax, bx) + eps and min(ay, by) - eps <= py <= max(ay, by) + eps


def find_zone(lat, lon, zones):
    """Определить зону, в которой находится точка.

    zones — список словарей {"zone_id", "kind", "polygon", "finish_fee", ...}.
    При попадании в несколько зон возвращается зона с наивысшим приоритетом.
    Сложность O(Z * V), где Z — число зон, V — среднее число вершин.
    """
    best = None
    for zone in zones:
        if not point_in_polygon(lat, lon, zone["polygon"]):
            continue
        if best is None or ZONE_PRIORITY[zone["kind"]] < ZONE_PRIORITY[best["kind"]]:
            best = zone
    return best


def check_finish_allowed(lat, lon, zones):
    """Можно ли завершить поездку в точке. Возвращает (разрешено, зона, сбор)."""
    zone = find_zone(lat, lon, zones)
    if zone is None or zone["kind"] == "forbidden":
        return False, zone, 0
    fee = zone.get("finish_fee", 0) if zone["kind"] == "paid" else 0
    return True, zone, fee
