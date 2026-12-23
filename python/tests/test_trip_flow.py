from datetime import date, datetime, timedelta

import pytest

from dryve_core import eligibility, trip_flow

T0 = datetime(2026, 11, 20, 9, 0, 0)


def at(minutes, seconds=0):
    return T0 + timedelta(minutes=minutes, seconds=seconds)


def test_happy_path_transitions():
    trip = {"trip_id": 1, "status": "reserved"}
    for event, expected in [("start", "driving"), ("park", "parked"), ("resume", "driving"), ("finish", "finished")]:
        trip, record = trip_flow.apply_event(trip, event, at(1))
        assert trip["status"] == expected
        assert record["kind"] == event
    assert trip["finished_at"] == at(1)


@pytest.mark.parametrize("state,event", [
    ("reserved", "park"), ("reserved", "finish"), ("driving", "start"), ("parked", "cancel"),
    ("finished", "start"), ("cancelled", "start"), ("expired", "resume"),
])
def test_invalid_transitions(state, event):
    assert not trip_flow.can_apply(state, event)
    with pytest.raises(ValueError):
        trip_flow.next_state(state, event)


def test_usage_from_events_rounds_up_each_kind():
    events = [
        {"kind": "reserve", "at": at(0)},
        {"kind": "start", "at": at(25)},             # 25 мин брони, 5 платных
        {"kind": "park", "at": at(40, 10)},          # 15 мин 10 с движения
        {"kind": "resume", "at": at(50, 10)},        # 10 мин ожидания
        {"kind": "finish", "at": at(62)},            # 11 мин 50 с движения
    ]
    usage = trip_flow.usage_from_events(events, free_reserve_min=20)
    assert usage == {"reserve_total_min": 25, "reserve_paid_min": 5, "drive_min": 27, "park_min": 10}


def test_usage_cancelled_reservation():
    events = [{"kind": "reserve", "at": at(0)}, {"kind": "cancel", "at": at(5)}]
    assert trip_flow.usage_from_events(events)["reserve_paid_min"] == 0


def test_replay_rejects_bad_logs():
    with pytest.raises(ValueError):
        trip_flow.replay([])
    with pytest.raises(ValueError):
        trip_flow.replay([{"kind": "start", "at": at(0)}])
    with pytest.raises(ValueError):
        trip_flow.replay([{"kind": "reserve", "at": at(5)}, {"kind": "start", "at": at(1)}])
    with pytest.raises(ValueError):
        trip_flow.replay([{"kind": "reserve", "at": at(0)}, {"kind": "finish", "at": at(1)}])


def test_reservation_expiry():
    assert not trip_flow.is_reservation_expired(at(0), at(40))
    assert trip_flow.is_reservation_expired(at(0), at(40, 1))


def test_has_active_trip_prevents_double_booking():
    trips = [
        {"customer_id": 1, "car_id": 10, "status": "finished"},
        {"customer_id": 2, "car_id": 11, "status": "parked"},
    ]
    assert not trip_flow.has_active_trip(trips, customer_id=1)
    assert not trip_flow.has_active_trip(trips, car_id=10)
    assert trip_flow.has_active_trip(trips, customer_id=2)
    assert trip_flow.has_active_trip(trips, car_id=11)


TODAY = date(2026, 11, 20)


def driver(**overrides):
    base = {"verification": "verified", "birth_date": date(2000, 5, 1),
            "license_issued_at": date(2019, 6, 1), "rating": 4.8, "unpaid_fines": 0}
    base.update(overrides)
    return base


def test_driver_ok():
    assert eligibility.check_driver(driver(), TODAY) == (True, [])


def test_full_years_birthday_edge():
    assert eligibility.full_years(date(2007, 11, 20), TODAY) == 19
    assert eligibility.full_years(date(2007, 11, 21), TODAY) == 18


@pytest.mark.parametrize("overrides,reason", [
    ({"verification": "pending"}, "документы не подтверждены"),
    ({"birth_date": date(2008, 1, 1)}, "возраст менее 19 лет"),
    ({"license_issued_at": None}, "нет водительского удостоверения"),
    ({"license_issued_at": date(2026, 3, 1)}, "стаж менее 1 г."),
    ({"rating": 3.0}, "рейтинг ниже 3.5"),
    ({"unpaid_fines": 1}, "есть неоплаченные штрафы"),
])
def test_driver_rejections(overrides, reason):
    ok, reasons = eligibility.check_driver(driver(**overrides), TODAY)
    assert not ok and reason in reasons


def test_premium_needs_more_experience():
    young = driver(birth_date=date(2004, 1, 1), license_issued_at=date(2024, 6, 1))
    assert eligibility.check_driver(young, TODAY, "economy")[0]
    ok, reasons = eligibility.check_driver(young, TODAY, "sport")
    assert not ok and reasons == ["возраст менее 23 лет", "стаж менее 3 г."]
