-- Проверка бизнес-правил физической модели. Запуск: psql "$DATABASE_URL" -f db/tests/constraints_test.sql
-- Каждый блок DO завершается ошибкой, если правило нарушено.
SET search_path TO dryve, public;
\set ON_ERROR_STOP on
BEGIN;

-- 1. Бронирование переводит автомобиль в статус reserved (триггер)
INSERT INTO trip (customer_id, car_id, tariff_id) VALUES (1, 1, 1);
DO $$ BEGIN
  IF (SELECT status FROM car WHERE car_id = 1) <> 'reserved' THEN RAISE EXCEPTION 'T1: триггер не сработал'; END IF;
END $$;

-- 2. Второе бронирование того же автомобиля отклоняется уникальным индексом
DO $$ BEGIN
  INSERT INTO trip (customer_id, car_id, tariff_id) VALUES (2, 1, 1);
  RAISE EXCEPTION 'T2: двойное бронирование автомобиля прошло';
EXCEPTION WHEN unique_violation THEN NULL; END $$;

-- 3. Клиент не может держать две активные поездки
DO $$ BEGIN
  INSERT INTO trip (customer_id, car_id, tariff_id) VALUES (1, 2, 1);
  RAISE EXCEPTION 'T3: вторая активная поездка клиента прошла';
EXCEPTION WHEN unique_violation THEN NULL; END $$;

-- 4. Начало и завершение поездки: машина в поездке, затем свободна в новой точке
UPDATE trip SET status = 'driving', started_at = now() WHERE car_id = 1 AND status = 'reserved';
DO $$ BEGIN
  IF (SELECT status FROM car WHERE car_id = 1) <> 'in_trip' THEN RAISE EXCEPTION 'T4a'; END IF;
END $$;
UPDATE trip SET status = 'finished', finished_at = now(), cost = 178.50, distance_km = 6.2,
       end_lat = 55.7600, end_lon = 37.6300, drive_min = 15
 WHERE car_id = 1 AND status = 'driving';
DO $$ BEGIN
  IF (SELECT status FROM car WHERE car_id = 1) <> 'available' THEN RAISE EXCEPTION 'T4b'; END IF;
  IF (SELECT lat FROM car WHERE car_id = 1) <> 55.7600 THEN RAISE EXCEPTION 'T4c: координаты не обновлены'; END IF;
END $$;

-- 5. Завершённая поездка без стоимости недопустима (CHECK)
DO $$ BEGIN
  INSERT INTO trip (customer_id, car_id, tariff_id, status, finished_at) VALUES (3, 2, 1, 'finished', now());
  RAISE EXCEPTION 'T5: завершённая поездка без стоимости прошла';
EXCEPTION WHEN check_violation THEN NULL; END $$;

-- 6. Уровень топлива вне диапазона 0..100 недопустим
DO $$ BEGIN
  UPDATE car SET fuel_level = 120 WHERE car_id = 2;
  RAISE EXCEPTION 'T6';
EXCEPTION WHEN check_violation THEN NULL; END $$;

-- 7. Пакетный тариф без длительности недопустим
DO $$ BEGIN
  INSERT INTO tariff (city_id, car_class, kind, name, drive_per_min, park_per_min) VALUES (1, 'economy', 'package', 'X', 1, 1);
  RAISE EXCEPTION 'T7';
EXCEPTION WHEN check_violation THEN NULL; END $$;

-- 8. Многоугольник зоны должен иметь не менее трёх вершин
DO $$ BEGIN
  INSERT INTO parking_zone (city_id, name, kind, polygon) VALUES (1, 'bad', 'finish', '[[1,1],[2,2]]');
  RAISE EXCEPTION 'T8';
EXCEPTION WHEN check_violation THEN NULL; END $$;

SELECT 'все проверки ограничений пройдены' AS result;
ROLLBACK;
