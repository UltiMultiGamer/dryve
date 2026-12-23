"""Жизненный цикл поездки как конечный автомат и подсчёт минут по журналу событий.

Состояния: reserved, driving, parked, finished, cancelled, expired.
Поездка — словарь, журнал событий — список словарей {"kind", "at"},
где "at" — datetime.
"""

import math
from itertools import pairwise

# Таблица переходов: (текущее состояние, событие) -> новое состояние
TRANSITIONS = {
    ("reserved", "start"): "driving",
    ("reserved", "cancel"): "cancelled",
    ("reserved", "expire"): "expired",
    ("driving", "park"): "parked",
    ("driving", "finish"): "finished",
    ("parked", "resume"): "driving",
    ("parked", "finish"): "finished",
}

ACTIVE_STATES = ("reserved", "driving", "parked")
FINAL_STATES = ("finished", "cancelled", "expired")

# Какое состояние тарифицируется в промежутке после события
SEGMENT_KIND = {"reserve": "reserve", "start": "drive", "resume": "drive", "park": "park"}

MAX_RESERVE_MIN = 40  # после этого бронь снимается автоматически


def next_state(state, event):
    """Новое состояние или исключение, если переход недопустим. O(1)."""
    key = (state, event)
    if key not in TRANSITIONS:
        raise ValueError("недопустимый переход: %s --%s-->" % (state, event))
    return TRANSITIONS[key]


def can_apply(state, event):
    return (state, event) in TRANSITIONS


def apply_event(trip, event, at):
    """Применить событие к поездке; возвращает новый словарь поездки и запись журнала."""
    new_state = next_state(trip["status"], event)
    updated = dict(trip)
    updated["status"] = new_state
    if event == "start":
        updated["started_at"] = at
    if new_state in FINAL_STATES:
        updated["finished_at"] = at
    record = {"trip_id": trip.get("trip_id"), "kind": event, "at": at}
    return updated, record


def replay(events):
    """Проверить корректность журнала, «проиграв» его через автомат. O(E)."""
    if not events or events[0]["kind"] != "reserve":
        raise ValueError("журнал должен начинаться с события reserve")
    state = "reserved"
    previous_at = events[0]["at"]
    for event in events[1:]:
        if event["at"] < previous_at:
            raise ValueError("события не упорядочены по времени")
        state = next_state(state, event["kind"])
        previous_at = event["at"]
    return state


def usage_from_events(events, free_reserve_min=20):
    """Подсчитать минуты бронирования, движения и ожидания по журналу. O(E).

    Каждый промежуток между соседними событиями относится к состоянию,
    установленному первым событием. Секунды суммируются по видам,
    затем округляются вверх до целых минут (начатая минута оплачивается).
    """
    replay(events)
    seconds = {"reserve": 0.0, "drive": 0.0, "park": 0.0}
    for current, following in pairwise(events):
        kind = SEGMENT_KIND.get(current["kind"])
        if kind is not None:
            seconds[kind] += (following["at"] - current["at"]).total_seconds()
    reserve_min = math.ceil(seconds["reserve"] / 60)
    return {
        "reserve_total_min": reserve_min,
        "reserve_paid_min": max(0, reserve_min - free_reserve_min),
        "drive_min": math.ceil(seconds["drive"] / 60),
        "park_min": math.ceil(seconds["park"] / 60),
    }


def is_reservation_expired(reserved_at, now, max_reserve_min=MAX_RESERVE_MIN):
    """Истекло ли время бронирования (для фонового снятия брони)."""
    return (now - reserved_at).total_seconds() > max_reserve_min * 60


def has_active_trip(trips, customer_id=None, car_id=None):
    """Есть ли активная поездка у клиента или автомобиля. O(n).

    Повторяет на прикладном уровне ограничение уникальности из СУБД
    и исключает двойное бронирование.
    """
    for trip in trips:
        if trip["status"] not in ACTIVE_STATES:
            continue
        if customer_id is not None and trip["customer_id"] == customer_id:
            return True
        if car_id is not None and trip["car_id"] == car_id:
            return True
    return False
