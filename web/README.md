# Dryve — веб-сервис

SvelteKit-приложение каршеринга поверх PostgreSQL. Общее описание проекта — в корневом `README.md`.

- `src/lib/core/` — алгоритмы (геопоиск, зоны, тарификация, автомат поездки, маршрут) и их тесты (`npm test`).
- `src/lib/server/` — подключение к БД (`pg` или встроенный PGlite), аутентификация, бизнес-операции.
- `src/routes/` — страницы (`/map`, `/trip`, `/trips`, `/tariffs`, `/fleet`, `/profile`) и API (`/api/cars`, `/api/estimate`).
- `scripts/db-init.js` — создание схемы и загрузка данных по `DATABASE_URL`.
- `scripts/e2e.mjs` — сквозной сценарий Playwright (вход → бронь → поездка → завершение), делает снимки экрана.

```bash
npm install
npm run dev        # http://localhost:5173, демо: demo@dryve.app / 123456
npm test
npm run build && npm start
```
