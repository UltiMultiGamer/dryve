# Dryve — каршеринг легковых автомобилей

Учебная практика (РТУ МИРЭА, ИиППО, осенний семестр 2026/2027).
Предметная область: **каршеринг легковых автомобилей**; базовый регион — Москва,
дополнительные — Санкт-Петербург и Республика Татарстан.

Проект автоматизирует основной бизнес-процесс оператора каршеринга: поиск и бронирование
автомобиля, проведение поездки, проверку зоны завершения, тарификацию и оплату,
обслуживание автопарка.

## Состав репозитория

| Каталог | Содержание | Этап практики |
|---|---|---|
| `db/` | Физическая модель данных PostgreSQL: 13 таблиц, ограничения, триггер, представления; генератор тестовых данных; проверки ограничений | Проектный |
| `python/` | Процедурная реализация алгоритмов (`dryve_core`) + pytest + замеры сложности | Аналитический |
| `java/` | Объектно-ориентированная реализация (Java 21, Maven) + JUnit + JDBC-репозиторий | Организационный |
| `web/` | Веб-сервис на SvelteKit поверх PostgreSQL (карта, бронирование, поездка, тарифы, панель автопарка) | Проектный |
| `testdata/` | Общие сценарии тарификации — одинаковые тесты для Python, Java и JavaScript | Тестирование |
| `.github/workflows/ci.yml` | Непрерывная интеграция: PostgreSQL + все тесты + сборка | Проектный |

## Быстрый старт

### Веб-сервис (без установки СУБД)

```bash
cd web
npm install
npm run dev
```

Без `DATABASE_URL` сервис запускает встроенный PostgreSQL (PGlite) и загружает
`db/schema.sql` и `db/seed.sql`. Демо-вход: `demo@dryve.app` / `123456`.

### Веб-сервис с сервером PostgreSQL

```bash
createdb dryve
export DATABASE_URL=postgresql://user:password@localhost:5432/dryve
cd web && npm run db:init && npm run build && npm start
```

Для облачных БД (Neon, Render и т.п.) дополнительно `DATABASE_SSL=true`. В продакшене задайте
`SESSION_SECRET` и `ORIGIN`.

### Python

```bash
cd python
pip install pytest pytest-cov ruff
pytest --cov=dryve_core     # 76 тестов
python -m dryve_core        # демонстрационный сценарий
python bench.py             # замеры времени
```

### Java

```bash
cd java
mvn test                    # 59 модульных тестов (+2 интеграционных при заданном DRYVE_JDBC_URL)
DRYVE_JDBC_URL='jdbc:postgresql://localhost:5432/dryve?user=...&password=...' mvn test   # + 2 интеграционных
mvn -q compile exec:java    # демонстрационный сценарий
```

### База данных

```bash
psql "$DATABASE_URL" -f db/schema.sql -f db/seed.sql
psql "$DATABASE_URL" -f db/tests/constraints_test.sql
python db/tools/generate_seed.py > db/seed.sql   # перегенерировать данные
```

## Ключевые решения

- Двойное бронирование исключено на уровне СУБД частичными уникальными индексами
  (`ux_trip_active_car`, `ux_trip_active_customer`) и продублировано проверкой в коде.
- Минуты поездки считаются по журналу событий (`trip_event`) через конечный автомат.
- Деньги считаются точно: `Decimal` (Python), `BigDecimal` (Java), целые единицы (JavaScript);
  все три реализации сверяются по `testdata/pricing_cases.json`.
- Маршрут заправщика: «ближайший сосед» + 2-opt с вычислением выигрыша за O(1).
