"""Поиск ближайших свободных автомобилей."""

import heapq

from .geo import haversine_km


def car_matches(car, car_class=None, min_fuel=0):
    """Фильтр автомобиля по статусу, классу и уровню топлива. O(1)."""
    if car["status"] != "available":
        return False
    if car_class is not None and car["car_class"] != car_class:
        return False
    return car["fuel_level"] >= min_fuel


def find_nearest_cars(cars, lat, lon, radius_km=3.0, limit=10, car_class=None, min_fuel=0):
    """Найти до `limit` ближайших подходящих автомобилей в радиусе `radius_km`.

    1. Линейный проход: фильтрация и расчёт расстояния — O(n).
    2. Выбор k наименьших через двоичную кучу — O(n log k).
    Итого O(n log k) по времени и O(k) дополнительной памяти.
    Возвращает список пар (расстояние_км, автомобиль) по возрастанию расстояния.
    """
    if limit <= 0:
        return []
    candidates = []
    for car in cars:
        if not car_matches(car, car_class, min_fuel):
            continue
        distance = haversine_km(lat, lon, car["lat"], car["lon"])
        if distance <= radius_km:
            candidates.append((round(distance, 3), car["car_id"], car))
    nearest = heapq.nsmallest(limit, candidates, key=lambda item: (item[0], item[1]))
    return [(distance, car) for distance, _, car in nearest]


def walking_minutes(distance_km, speed_kmh=4.5):
    """Оценка времени пешком до автомобиля, минуты (округление вверх)."""
    minutes = distance_km / speed_kmh * 60
    return max(1, int(-(-minutes // 1)))
