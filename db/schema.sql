-- =====================================================================
-- Dryve — каршеринг легковых автомобилей
-- Физическая модель данных. СУБД: PostgreSQL 15+
-- =====================================================================
-- Скрипт идемпотентен: удаляет и пересоздаёт схему dryve.
-- Запуск:  psql "$DATABASE_URL" -f db/schema.sql
-- =====================================================================

DROP SCHEMA IF EXISTS dryve CASCADE;
CREATE SCHEMA dryve;
SET search_path TO dryve, public;

-- ---------------------------------------------------------------------
-- Справочники
-- ---------------------------------------------------------------------

-- Город присутствия сервиса (регион РФ)
CREATE TABLE city (
    city_id      SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name         VARCHAR(64)  NOT NULL UNIQUE,
    region       VARCHAR(128) NOT NULL,
    timezone     VARCHAR(40)  NOT NULL DEFAULT 'Europe/Moscow',
    center_lat   NUMERIC(9,6) NOT NULL,
    center_lon   NUMERIC(9,6) NOT NULL
);

-- Модель автомобиля (марка/модель/класс)
CREATE TABLE car_model (
    model_id      SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    brand         VARCHAR(40) NOT NULL,
    model         VARCHAR(40) NOT NULL,
    car_class     VARCHAR(12) NOT NULL
                  CHECK (car_class IN ('economy', 'comfort', 'premium', 'sport')),
    body_type     VARCHAR(20) NOT NULL,
    transmission  VARCHAR(10) NOT NULL DEFAULT 'auto'
                  CHECK (transmission IN ('auto', 'manual')),
    fuel_type     VARCHAR(10) NOT NULL DEFAULT 'petrol'
                  CHECK (fuel_type IN ('petrol', 'diesel', 'electric', 'hybrid')),
    seats         SMALLINT    NOT NULL CHECK (seats BETWEEN 2 AND 9),
    engine        VARCHAR(40) NOT NULL,
    image_url     VARCHAR(255),
    UNIQUE (brand, model)
);

-- Тариф: поминутный либо пакет (часы/сутки)
CREATE TABLE tariff (
    tariff_id       SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    city_id         SMALLINT     NOT NULL REFERENCES city (city_id),
    car_class       VARCHAR(12)  NOT NULL
                    CHECK (car_class IN ('economy', 'comfort', 'premium', 'sport')),
    kind            VARCHAR(8)   NOT NULL CHECK (kind IN ('minute', 'package')),
    name            VARCHAR(40)  NOT NULL,
    drive_per_min   NUMERIC(8,2) NOT NULL CHECK (drive_per_min >= 0),
    park_per_min    NUMERIC(8,2) NOT NULL CHECK (park_per_min >= 0),
    package_minutes INTEGER      CHECK (package_minutes > 0),
    package_price   NUMERIC(10,2) CHECK (package_price >= 0),
    km_included     INTEGER      CHECK (km_included >= 0),
    overrun_per_km  NUMERIC(8,2) NOT NULL DEFAULT 0 CHECK (overrun_per_km >= 0),
    free_reserve_min SMALLINT    NOT NULL DEFAULT 20 CHECK (free_reserve_min >= 0),
    is_active       BOOLEAN      NOT NULL DEFAULT TRUE,
    -- у пакетного тарифа обязательны длительность и цена
    CHECK (kind = 'minute'
           OR (package_minutes IS NOT NULL AND package_price IS NOT NULL AND km_included IS NOT NULL)),
    UNIQUE (city_id, car_class, name)
);

-- Зона на карте: разрешённое завершение, запрет, платная (аэропорт)
CREATE TABLE parking_zone (
    zone_id     SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    city_id     SMALLINT     NOT NULL REFERENCES city (city_id),
    name        VARCHAR(80)  NOT NULL,
    kind        VARCHAR(10)  NOT NULL CHECK (kind IN ('finish', 'forbidden', 'paid')),
    finish_fee  NUMERIC(8,2) NOT NULL DEFAULT 0 CHECK (finish_fee >= 0),
    -- многоугольник: JSON-массив вершин [[lat, lon], ...]
    -- (без PostGIS для переносимости; при росте — geography(Polygon))
    polygon     JSONB        NOT NULL CHECK (jsonb_typeof(polygon) = 'array'
                                             AND jsonb_array_length(polygon) >= 3)
);

-- ---------------------------------------------------------------------
-- Участники процесса
-- ---------------------------------------------------------------------

-- Клиент (водитель)
CREATE TABLE customer (
    customer_id        INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email              VARCHAR(120) NOT NULL UNIQUE,
    password_hash      VARCHAR(255) NOT NULL,
    full_name          VARCHAR(120) NOT NULL,
    phone              VARCHAR(20)  NOT NULL UNIQUE,
    birth_date         DATE         NOT NULL,
    license_number     VARCHAR(20)  UNIQUE,
    license_issued_at  DATE,
    verification       VARCHAR(10)  NOT NULL DEFAULT 'pending'
                       CHECK (verification IN ('pending', 'verified', 'rejected', 'blocked')),
    rating             NUMERIC(3,2) NOT NULL DEFAULT 5.00 CHECK (rating BETWEEN 0 AND 5),
    home_city_id       SMALLINT     REFERENCES city (city_id),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK (license_issued_at IS NULL OR license_issued_at > birth_date)
);

-- Сотрудник оператора (заправщик, механик, оператор поддержки)
CREATE TABLE staff (
    staff_id   SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name  VARCHAR(120) NOT NULL,
    role       VARCHAR(12)  NOT NULL CHECK (role IN ('refueler', 'mechanic', 'operator', 'washer')),
    city_id    SMALLINT     NOT NULL REFERENCES city (city_id),
    is_active  BOOLEAN      NOT NULL DEFAULT TRUE
);

-- ---------------------------------------------------------------------
-- Автопарк
-- ---------------------------------------------------------------------

CREATE TABLE car (
    car_id        INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    model_id      SMALLINT     NOT NULL REFERENCES car_model (model_id),
    city_id       SMALLINT     NOT NULL REFERENCES city (city_id),
    plate         VARCHAR(12)  NOT NULL UNIQUE,
    vin           CHAR(17)     NOT NULL UNIQUE,
    year          SMALLINT     NOT NULL CHECK (year BETWEEN 2010 AND 2030),
    color         VARCHAR(20)  NOT NULL,
    status        VARCHAR(10)  NOT NULL DEFAULT 'available'
                  CHECK (status IN ('available', 'reserved', 'in_trip', 'service', 'offline')),
    lat           NUMERIC(9,6) NOT NULL CHECK (lat BETWEEN -90 AND 90),
    lon           NUMERIC(9,6) NOT NULL CHECK (lon BETWEEN -180 AND 180),
    fuel_level    SMALLINT     NOT NULL CHECK (fuel_level BETWEEN 0 AND 100),
    mileage_km    INTEGER      NOT NULL CHECK (mileage_km >= 0),
    last_seen_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- Основной бизнес-процесс: поездка
-- ---------------------------------------------------------------------
-- Жизненный цикл:  reserved -> driving <-> parked -> finished
--                  reserved -> cancelled | expired

CREATE TABLE trip (
    trip_id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id        INTEGER      NOT NULL REFERENCES customer (customer_id),
    car_id             INTEGER      NOT NULL REFERENCES car (car_id),
    tariff_id          SMALLINT     NOT NULL REFERENCES tariff (tariff_id),
    status             VARCHAR(10)  NOT NULL DEFAULT 'reserved'
                       CHECK (status IN ('reserved', 'driving', 'parked', 'finished', 'cancelled', 'expired')),
    surge              NUMERIC(3,2) NOT NULL DEFAULT 1.00 CHECK (surge BETWEEN 1.00 AND 3.00),
    reserved_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    started_at         TIMESTAMPTZ,
    finished_at        TIMESTAMPTZ,
    start_lat          NUMERIC(9,6),
    start_lon          NUMERIC(9,6),
    end_lat            NUMERIC(9,6),
    end_lon            NUMERIC(9,6),
    finish_zone_id     SMALLINT     REFERENCES parking_zone (zone_id),
    distance_km        NUMERIC(8,2) NOT NULL DEFAULT 0 CHECK (distance_km >= 0),
    reserve_paid_min   INTEGER      NOT NULL DEFAULT 0 CHECK (reserve_paid_min >= 0),
    drive_min          INTEGER      NOT NULL DEFAULT 0 CHECK (drive_min >= 0),
    park_min           INTEGER      NOT NULL DEFAULT 0 CHECK (park_min >= 0),
    cost               NUMERIC(10,2) CHECK (cost >= 0),
    CHECK (started_at IS NULL OR started_at >= reserved_at),
    CHECK (finished_at IS NULL OR started_at IS NULL OR finished_at >= started_at),
    CHECK (status <> 'finished' OR (finished_at IS NOT NULL AND cost IS NOT NULL))
);

-- Ключевое бизнес-правило на уровне СУБД: у автомобиля и у клиента
-- может быть не более одной активной поездки (защита от двойного бронирования).
CREATE UNIQUE INDEX ux_trip_active_car
    ON trip (car_id) WHERE status IN ('reserved', 'driving', 'parked');
CREATE UNIQUE INDEX ux_trip_active_customer
    ON trip (customer_id) WHERE status IN ('reserved', 'driving', 'parked');

-- Журнал событий поездки (для расчёта минут и разбора спорных ситуаций)
CREATE TABLE trip_event (
    event_id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    trip_id     BIGINT       NOT NULL REFERENCES trip (trip_id) ON DELETE CASCADE,
    kind        VARCHAR(10)  NOT NULL
                CHECK (kind IN ('reserve', 'start', 'park', 'resume', 'finish', 'cancel', 'expire')),
    occurred_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    lat         NUMERIC(9,6),
    lon         NUMERIC(9,6),
    fuel_level  SMALLINT     CHECK (fuel_level BETWEEN 0 AND 100)
);

CREATE TABLE payment (
    payment_id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    trip_id      BIGINT        REFERENCES trip (trip_id),
    customer_id  INTEGER       NOT NULL REFERENCES customer (customer_id),
    amount       NUMERIC(10,2) NOT NULL CHECK (amount > 0),
    purpose      VARCHAR(10)   NOT NULL DEFAULT 'trip' CHECK (purpose IN ('trip', 'fine', 'deposit')),
    status       VARCHAR(10)   NOT NULL DEFAULT 'pending'
                 CHECK (status IN ('pending', 'paid', 'failed', 'refunded')),
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now()
);

-- Штрафы (камеры ГИБДД, неправильная парковка, курение и т.п.)
CREATE TABLE fine (
    fine_id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    trip_id      BIGINT        NOT NULL REFERENCES trip (trip_id),
    customer_id  INTEGER       NOT NULL REFERENCES customer (customer_id),
    kind         VARCHAR(12)   NOT NULL CHECK (kind IN ('traffic', 'parking', 'damage', 'smoking', 'other')),
    amount       NUMERIC(10,2) NOT NULL CHECK (amount > 0),
    status       VARCHAR(10)   NOT NULL DEFAULT 'issued' CHECK (status IN ('issued', 'paid', 'disputed', 'cancelled')),
    issued_at    TIMESTAMPTZ   NOT NULL DEFAULT now()
);

-- Осмотр автомобиля клиентом перед поездкой (фотофиксация повреждений)
CREATE TABLE damage_report (
    report_id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    car_id       INTEGER      NOT NULL REFERENCES car (car_id),
    trip_id      BIGINT       REFERENCES trip (trip_id),
    customer_id  INTEGER      REFERENCES customer (customer_id),
    description  VARCHAR(500) NOT NULL,
    photo_url    VARCHAR(255),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Задачи обслуживания (заправка, мойка, ремонт, перегон)
CREATE TABLE service_task (
    task_id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    car_id       INTEGER     NOT NULL REFERENCES car (car_id),
    kind         VARCHAR(10) NOT NULL CHECK (kind IN ('refuel', 'wash', 'repair', 'relocate', 'inspect')),
    priority     SMALLINT    NOT NULL DEFAULT 3 CHECK (priority BETWEEN 1 AND 5),
    status       VARCHAR(12) NOT NULL DEFAULT 'open'
                 CHECK (status IN ('open', 'in_progress', 'done', 'cancelled')),
    assignee_id  SMALLINT    REFERENCES staff (staff_id),
    route_order  SMALLINT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    done_at      TIMESTAMPTZ
);

-- ---------------------------------------------------------------------
-- Индексы под типовые запросы
-- ---------------------------------------------------------------------
CREATE INDEX ix_car_city_status   ON car (city_id, status);
CREATE INDEX ix_car_geo           ON car (lat, lon);
CREATE INDEX ix_trip_customer     ON trip (customer_id, reserved_at DESC);
CREATE INDEX ix_trip_car          ON trip (car_id, reserved_at DESC);
CREATE INDEX ix_trip_event_trip   ON trip_event (trip_id, occurred_at);
CREATE INDEX ix_payment_customer  ON payment (customer_id, created_at DESC);
CREATE INDEX ix_fine_customer     ON fine (customer_id);
CREATE INDEX ix_service_open      ON service_task (status, priority) WHERE status IN ('open', 'in_progress');

-- ---------------------------------------------------------------------
-- Триггер: статус автомобиля синхронизируется со статусом поездки
-- ---------------------------------------------------------------------
CREATE OR REPLACE FUNCTION sync_car_status() RETURNS trigger AS $$
BEGIN
    IF NEW.status = 'reserved' THEN
        UPDATE car SET status = 'reserved' WHERE car_id = NEW.car_id;
    ELSIF NEW.status IN ('driving', 'parked') THEN
        UPDATE car SET status = 'in_trip' WHERE car_id = NEW.car_id;
    ELSIF NEW.status IN ('finished', 'cancelled', 'expired') THEN
        UPDATE car SET status = 'available',
                       lat = COALESCE(NEW.end_lat, lat),
                       lon = COALESCE(NEW.end_lon, lon),
                       mileage_km = mileage_km + CEIL(NEW.distance_km)::int,
                       last_seen_at = now()
         WHERE car_id = NEW.car_id AND status IN ('reserved', 'in_trip');
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_trip_sync_car
    AFTER INSERT OR UPDATE OF status ON trip
    FOR EACH ROW EXECUTE FUNCTION sync_car_status();

-- ---------------------------------------------------------------------
-- Представления для отчётности
-- ---------------------------------------------------------------------

-- Выручка и загрузка автопарка по дням и классам
CREATE VIEW v_daily_revenue AS
SELECT date_trunc('day', t.finished_at)::date AS day,
       c.city_id,
       m.car_class,
       count(*)                               AS trips,
       sum(t.cost)                            AS revenue,
       sum(t.drive_min + t.park_min)          AS rented_minutes,
       round(avg(t.distance_km), 1)           AS avg_km
  FROM trip t
  JOIN car c       ON c.car_id = t.car_id
  JOIN car_model m ON m.model_id = c.model_id
 WHERE t.status = 'finished'
 GROUP BY 1, 2, 3;

-- Доступные автомобили (для клиентского приложения)
CREATE VIEW v_available_cars AS
SELECT c.car_id, c.plate, c.city_id, c.lat, c.lon, c.fuel_level, c.year, c.color,
       m.brand, m.model, m.car_class, m.body_type, m.seats, m.transmission,
       m.fuel_type, m.engine, m.image_url
  FROM car c
  JOIN car_model m ON m.model_id = c.model_id
 WHERE c.status = 'available';
