"""Генератор тестовых данных db/seed.sql.

Детерминирован (random.seed), стоимость исторических поездок считается
теми же функциями, что и в процедурной реализации (python/dryve_core).

Запуск из корня репозитория:  python db/tools/generate_seed.py > db/seed.sql
"""

import hashlib
import json
import random
import sys
from datetime import date, datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "python"))

from dryve_core import pricing  # noqa: E402

random.seed(2026)
NOW = datetime(2026, 11, 19, 12, 0, tzinfo=timezone.utc)

CITIES = [
    # name, region, lat, lon, price factor
    ("Москва", "г. Москва", 55.755800, 37.617300, 1.00),
    ("Санкт-Петербург", "г. Санкт-Петербург", 59.938600, 30.314100, 0.92),
    ("Казань", "Республика Татарстан", 55.796300, 49.108800, 0.80),
]

MODELS = [
    # brand, model, class, body, seats, engine, image
    ("Hyundai", "Elantra", "economy", "Седан", 5, "1.6 л, 128 л.с.", "/images/generic/hyundai_elantra_1_9.webp"),
    ("Honda", "Civic", "economy", "Седан", 5, "1.5 л, 150 л.с.", "/images/generic/honda_civic_1_4.webp"),
    ("Volkswagen", "Jetta", "economy", "Седан", 5, "1.4 л, 150 л.с.", "/images/generic/vw_jetta_1_15.webp"),
    ("Toyota", "Camry", "comfort", "Седан", 5, "2.5 л, 200 л.с.", "/images/generic/toyota_camry_1_1.webp"),
    ("Ford", "Escape", "comfort", "Кроссовер", 5, "2.0 л, 250 л.с.", "/images/generic/ford_escape_1_12.webp"),
    ("Mercedes-Benz", "S-Class", "premium", "Седан", 5, "3.0 л, 367 л.с.", "/images/luxury/mercedes_s_class_1_7.webp"),
    ("Land Rover", "Range Rover", "premium", "Внедорожник", 5, "3.0 л, 400 л.с.", "/images/luxury/range_rover_1_12.webp"),
    ("BMW", "M4", "sport", "Купе", 4, "3.0 л, 510 л.с.", "/images/sports/bmw_m4_1_9.webp"),
    ("Porsche", "911", "sport", "Купе", 4, "3.0 л, 385 л.с.", "/images/sports/porsche_911_1_1.webp"),
]

# class: drive, park, (1ч цена, км), (3ч цена, км), (сутки цена, км), перепробег
BASE_RATES = {
    "economy": (11.90, 4.50, (690, 30), (1690, 70), (3590, 200), 12),
    "comfort": (15.90, 5.50, (890, 30), (2190, 70), (4690, 200), 14),
    "premium": (29.90, 9.90, (1690, 30), (4290, 70), (8990, 200), 25),
    "sport":   (39.90, 12.90, (2290, 30), (5690, 70), (11990, 200), 35),
}

FLEET_SIZE = {"Москва": 60, "Санкт-Петербург": 20, "Казань": 12}
COLORS = ["белый", "чёрный", "серый", "синий", "серебристый", "красный"]
PLATE_LETTERS = "АВЕКМНОРСТУХ"
REGION_CODE = {"Москва": "777", "Санкт-Петербург": "178", "Казань": "116"}

# Зоны: многоугольники [lat, lon]
ZONES = {
    "Москва": [
        ("Москва в пределах МКАД", "finish", 0,
         [[55.911, 37.588], [55.887, 37.727], [55.819, 37.838], [55.712, 37.842], [55.622, 37.770],
          [55.574, 37.597], [55.610, 37.471], [55.690, 37.411], [55.789, 37.372], [55.868, 37.420]]),
        ("Кремль и Красная площадь", "forbidden", 0,
         [[55.7565, 37.6130], [55.7560, 37.6250], [55.7500, 37.6260], [55.7490, 37.6130]]),
        ("Аэропорт Шереметьево", "paid", 300,
         [[55.990, 37.380], [55.990, 37.450], [55.955, 37.450], [55.955, 37.380]]),
        ("Аэропорт Внуково", "paid", 300,
         [[55.610, 37.230], [55.610, 37.300], [55.585, 37.300], [55.585, 37.230]]),
    ],
    "Санкт-Петербург": [
        ("Санкт-Петербург в пределах КАД", "finish", 0,
         [[60.060, 30.240], [60.050, 30.420], [59.960, 30.530], [59.850, 30.500], [59.820, 30.330],
          [59.830, 30.150], [59.900, 30.200], [59.990, 30.180]]),
        ("Аэропорт Пулково", "paid", 250,
         [[59.815, 30.240], [59.815, 30.320], [59.790, 30.320], [59.790, 30.240]]),
    ],
    "Казань": [
        ("Казань", "finish", 0,
         [[55.880, 49.020], [55.870, 49.250], [55.740, 49.260], [55.700, 49.100], [55.760, 48.990]]),
        ("Аэропорт Казань", "paid", 200,
         [[55.620, 49.250], [55.620, 49.310], [55.595, 49.310], [55.595, 49.250]]),
    ],
}

FIRST = ["Алексей", "Мария", "Иван", "Анна", "Дмитрий", "Екатерина", "Сергей", "Ольга", "Артём", "Елена",
         "Тимур", "Алия", "Никита", "Дарья", "Руслан", "Полина"]
LAST = ["Иванов", "Смирнова", "Кузнецов", "Попова", "Соколов", "Лебедева", "Козлов", "Новикова",
        "Морозов", "Волкова", "Сафин", "Галиева", "Павлов", "Фёдорова", "Хабибуллин", "Орлова"]
STAFF = [("Пётр Заправкин", "refueler"), ("Ринат Сабиров", "mechanic"), ("Ирина Белова", "operator"),
         ("Глеб Мойкин", "washer")]


def q(value):
    """SQL-литерал."""
    if value is None:
        return "NULL"
    if isinstance(value, bool):
        return "TRUE" if value else "FALSE"
    if isinstance(value, (int, float)):
        return str(value)
    if isinstance(value, datetime):
        return "'" + value.isoformat() + "'"
    if isinstance(value, date):
        return "'" + value.isoformat() + "'"
    return "'" + str(value).replace("'", "''") + "'"


def insert(table, columns, rows):
    out = ["INSERT INTO %s (%s) VALUES" % (table, ", ".join(columns))]
    out.append(",\n".join("  (" + ", ".join(q(v) for v in row) + ")" for row in rows) + ";")
    return "\n".join(out)


def password_hash(password, salt):
    """scrypt (N=16384, r=8, p=1, 64 байта) — совместим с Node.js crypto.scryptSync."""
    digest = hashlib.scrypt(password.encode(), salt=salt.encode(), n=16384, r=8, p=1, dklen=64)
    return "scrypt$%s$%s" % (salt, digest.hex())


def plate(i, city):
    letters = PLATE_LETTERS
    return "%s%03d%s%s%s" % (letters[i % 12], 100 + i, letters[(i * 7) % 12], letters[(i * 5) % 12],
                             REGION_CODE[city])


def vin(i):
    alphabet = "ABCDEFGHJKLMNPRSTUVWXYZ0123456789"
    return "".join(random.choice(alphabet) for _ in range(11)) + "%06d" % i


def main():
    parts = ["-- Сгенерировано db/tools/generate_seed.py. Не редактировать вручную.",
             "SET search_path TO dryve, public;", "BEGIN;"]

    parts.append(insert("city", ["name", "region", "center_lat", "center_lon"],
                        [(c[0], c[1], c[2], c[3]) for c in CITIES]))
    parts.append(insert("car_model", ["brand", "model", "car_class", "body_type", "seats", "engine", "image_url"],
                        MODELS))

    # Тарифы
    tariffs = []  # dicts для расчёта
    tariff_rows = []
    for city_id, city in enumerate(CITIES, start=1):
        factor = city[4]
        for car_class, (drive, park, h1, h3, day, overrun) in BASE_RATES.items():
            d, p = round(drive * factor, 2), round(park * factor, 2)
            specs = [("Поминутный", "minute", None, None, None),
                     ("1 час", "package", 60, round(h1[0] * factor), h1[1]),
                     ("3 часа", "package", 180, round(h3[0] * factor), h3[1]),
                     ("Сутки", "package", 1440, round(day[0] * factor), day[1])]
            for name, kind, minutes, price, km in specs:
                tariff_id = len(tariffs) + 1
                tariffs.append({"tariff_id": tariff_id, "city_id": city_id, "car_class": car_class, "kind": kind,
                                "name": name, "drive_per_min": d, "park_per_min": p, "free_reserve_min": 20,
                                "package_minutes": minutes, "package_price": price, "km_included": km,
                                "overrun_per_km": overrun if kind == "package" else 0})
                tariff_rows.append((city_id, car_class, kind, name, d, p, minutes, price, km,
                                    overrun if kind == "package" else 0, 20))
    parts.append(insert("tariff", ["city_id", "car_class", "kind", "name", "drive_per_min", "park_per_min",
                                   "package_minutes", "package_price", "km_included", "overrun_per_km",
                                   "free_reserve_min"], tariff_rows))

    zone_rows = []
    for city_id, city in enumerate(CITIES, start=1):
        for name, kind, fee, poly in ZONES[city[0]]:
            zone_rows.append((city_id, name, kind, fee, json.dumps(poly)))
    parts.append(insert("parking_zone", ["city_id", "name", "kind", "finish_fee", "polygon"], zone_rows))

    # Клиенты
    customers = [("demo@dryve.app", password_hash("123456", "dryve-demo-salt"), "Демо Пользователь",
                  "+79990000001", date(2001, 3, 14), "7700123456", date(2020, 8, 1), "verified", 4.92, 1)]
    for i in range(1, 40):
        first, last = FIRST[i % 16], LAST[(i * 3) % 16]
        fem = first.endswith("а") or first.endswith("я")
        if fem and not last.endswith("а"):
            last += "а"
        if not fem and last.endswith("а"):
            last = last[:-1]
        birth = date(1975 + random.randint(0, 30), random.randint(1, 12), random.randint(1, 28))
        issued = date(min(birth.year + 18 + random.randint(0, 10), 2025), random.randint(1, 12), random.randint(1, 28))
        status = "verified" if i % 13 else "pending"
        customers.append(("user%02d@example.com" % i, password_hash("password", "salt%02d" % i),
                          "%s %s" % (first, last), "+7999%07d" % (i + 1), birth, "77%08d" % (i * 7919),
                          issued, status, round(random.uniform(4.2, 5.0), 2), 1 + (i % 3 == 0) + (i % 5 == 0)))
    parts.append(insert("customer", ["email", "password_hash", "full_name", "phone", "birth_date", "license_number",
                                     "license_issued_at", "verification", "rating", "home_city_id"], customers))

    staff_rows = [(n, r, c) for c in (1, 2, 3) for n, r in STAFF]
    parts.append(insert("staff", ["full_name", "role", "city_id"], staff_rows))

    # Автопарк
    cars = []
    car_rows = []
    model_classes = {i + 1: m[2] for i, m in enumerate(MODELS)}
    for city_id, city in enumerate(CITIES, start=1):
        for _ in range(FLEET_SIZE[city[0]]):
            idx = len(cars) + 1
            model_id = random.choices(range(1, len(MODELS) + 1), weights=[6, 6, 5, 4, 3, 1, 1, 1, 1])[0]
            spread = 0.06 if city_id == 1 else 0.04
            lat = round(city[2] + random.uniform(-spread, spread), 6)
            lon = round(city[3] + random.uniform(-spread * 1.7, spread * 1.7), 6)
            if city_id == 1 and 55.749 < lat < 55.757 and 37.612 < lon < 37.627:  # не ставим в запретную зону
                lat += 0.01
            status = "service" if idx % 23 == 0 else "available"
            fuel = random.randint(6, 100)
            cars.append({"car_id": idx, "city_id": city_id, "car_class": model_classes[model_id]})
            car_rows.append((model_id, city_id, plate(idx, city[0]), vin(idx), random.randint(2021, 2025),
                             random.choice(COLORS), status, lat, lon, fuel, random.randint(5000, 90000)))
    parts.append(insert("car", ["model_id", "city_id", "plate", "vin", "year", "color", "status", "lat", "lon",
                                "fuel_level", "mileage_km"], car_rows))

    # История поездок за 60 дней (без триггера: исторические данные)
    parts.append("ALTER TABLE trip DISABLE TRIGGER trg_trip_sync_car;")
    trip_rows, event_rows, payment_rows = [], [], []
    verified = [i + 1 for i, c in enumerate(customers) if c[7] == "verified"]
    for trip_id in range(1, 601):
        car = random.choice(cars)
        customer_id = 1 if trip_id % 40 == 0 else random.choice(verified)
        options = [t for t in tariffs if t["city_id"] == car["city_id"] and t["car_class"] == car["car_class"]]
        reserved_at = NOW - timedelta(days=random.uniform(0.5, 60))
        roll = random.random()
        if roll < 0.06:
            status = "cancelled"
            end = reserved_at + timedelta(minutes=random.randint(2, 15))
            trip_rows.append((customer_id, car["car_id"], options[0]["tariff_id"], status, 1.0, reserved_at,
                              None, end, 0, 0, 0, 0, None))
            event_rows += [(trip_id, "reserve", reserved_at), (trip_id, "cancel", end)]
            continue
        reserve_min = random.randint(2, 28)
        long_trip = random.random() < 0.12
        drive = random.randint(90, 300) if long_trip else random.randint(6, 55)
        park = random.randint(0, 120) if long_trip else random.choice([0, 0, 0, random.randint(3, 25)])
        km = round(drive * random.uniform(0.35, 0.8), 1)
        surge = random.choice([1.0] * 6 + [1.1, 1.2, 1.3])
        usage = {"reserve_paid_min": max(0, reserve_min - 20), "drive_min": drive, "park_min": park,
                 "distance_km": km}
        tariff, _ = pricing.choose_best_tariff(options, usage, surge) if long_trip else (options[0], None)
        cost = pricing.tariff_cost(tariff, usage, surge)
        if random.random() < 0.08:
            cost += 300  # завершение в аэропорту
        started = reserved_at + timedelta(minutes=reserve_min)
        finished = started + timedelta(minutes=drive + park)
        trip_rows.append((customer_id, car["car_id"], tariff["tariff_id"], "finished", surge, reserved_at,
                          started, finished, km, usage["reserve_paid_min"], drive, park, str(cost)))
        event_rows += [(trip_id, "reserve", reserved_at), (trip_id, "start", started)]
        if park:
            park_at = started + timedelta(minutes=drive // 2)
            event_rows += [(trip_id, "park", park_at), (trip_id, "resume", park_at + timedelta(minutes=park))]
        event_rows.append((trip_id, "finish", finished))
        payment_rows.append((trip_id, customer_id, str(cost), "trip", "paid", finished))

    parts.append(insert("trip", ["customer_id", "car_id", "tariff_id", "status", "surge", "reserved_at",
                                 "started_at", "finished_at", "distance_km", "reserve_paid_min", "drive_min",
                                 "park_min", "cost"], trip_rows))
    parts.append(insert("trip_event", ["trip_id", "kind", "occurred_at"], event_rows))
    parts.append(insert("payment", ["trip_id", "customer_id", "amount", "purpose", "status", "created_at"],
                        payment_rows))
    parts.append("ALTER TABLE trip ENABLE TRIGGER trg_trip_sync_car;")

    parts.append(insert("fine", ["trip_id", "customer_id", "kind", "amount", "status"],
                        [(40, 1, "parking", 500, "paid"), (17, trip_rows[16][0], "traffic", 750, "issued")]))
    parts.append(insert("damage_report", ["car_id", "customer_id", "description"],
                        [(3, 1, "Царапина на заднем бампере слева"), (8, 2, "Скол на лобовом стекле")]))

    low_fuel = [i + 1 for i, row in enumerate(car_rows) if row[9] < 25]
    parts.append(insert("service_task", ["car_id", "kind", "priority", "status"],
                        [(cid, "refuel", 1 if car_rows[cid - 1][9] < 10 else 3, "open") for cid in low_fuel]
                        + [(23, "repair", 2, "in_progress"), (46, "wash", 4, "open")]))
    parts.append("COMMIT;")
    print("\n\n".join(parts))


if __name__ == "__main__":
    main()
