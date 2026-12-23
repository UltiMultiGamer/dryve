import { readFileSync } from 'node:fs';
import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { checkFinishAllowed, haversineKm, pointInPolygon } from './geo.js';
import { chooseBestTariff, formatRub, surgeCoefficient, tariffCostKop } from './pricing.js';
import { findNearestCars } from './search.js';
import { checkDriver } from './eligibility.js';
import { canApply, usageFromEvents } from './tripFlow.js';
import { planRoute, routeLength, selectCarsForRefuel } from './service.js';

const DATA = JSON.parse(readFileSync(new URL('../../../../testdata/pricing_cases.json', import.meta.url), 'utf8'));

describe('pricing: общие сценарии (те же, что у Python и Java)', () => {
	for (const c of DATA.cases) {
		it(c.name, () => {
			for (const t of DATA.tariffs) {
				assert.equal(formatRub(tariffCostKop(t, c.usage, c.surge)), c.expected[String(t.tariff_id)]);
			}
			assert.equal(chooseBestTariff(DATA.tariffs, c.usage, c.surge).tariff.tariff_id, c.best);
		});
	}

	it('коэффициент спроса', () => {
		assert.deepEqual([surgeCoefficient(10, 5), surgeCoefficient(10, 12), surgeCoefficient(10, 16), surgeCoefficient(0, 3)], [1, 1.1, 1.2, 2]);
	});
});

describe('geo и поиск', () => {
	const square = [[0, 0], [0, 10], [10, 10], [10, 0]];
	it('расстояние Москва — Петербург', () => {
		assert.ok(Math.abs(haversineKm(55.7558, 37.6173, 59.9386, 30.3141) - 634) < 3);
	});
	it('точка в многоугольнике', () => {
		assert.deepEqual([pointInPolygon(5, 5, square), pointInPolygon(0, 5, square), pointInPolygon(11, 5, square)], [true, true, false]);
	});
	it('запретная зона важнее разрешённой, платная добавляет сбор', () => {
		const zones = [
			{ kind: 'finish', finish_fee: 0, polygon: square },
			{ kind: 'forbidden', finish_fee: 0, polygon: [[4, 4], [4, 6], [6, 6], [6, 4]] },
			{ kind: 'paid', finish_fee: '300.00', polygon: [[8, 8], [8, 12], [12, 12], [12, 8]] }
		];
		assert.equal(checkFinishAllowed(5, 5, zones).allowed, false);
		assert.equal(checkFinishAllowed(9, 9, zones).fee, 300);
		assert.equal(checkFinishAllowed(20, 20, zones).allowed, false);
	});
	it('ближайшие машины', () => {
		const car = (car_id, lat, lon, status = 'available', car_class = 'economy', fuel_level = 80) =>
			({ car_id, lat, lon, status, car_class, fuel_level });
		const cars = [car(1, 55.753, 37.62), car(2, 55.76, 37.63), car(3, 55.7525, 37.618, 'in_trip'),
			car(4, 55.77, 37.65, 'available', 'comfort'), car(5, 55.7521, 37.6176, 'available', 'economy', 10)];
		assert.deepEqual(findNearestCars(cars, 55.752, 37.6175, { radiusKm: 5, minFuel: 20 }).map((h) => h.car.car_id), [1, 2, 4]);
	});
});

describe('поездка и допуск', () => {
	const t = (m, s = 0) => new Date(Date.UTC(2026, 10, 20, 9, m, s));
	it('минуты по журналу событий', () => {
		const events = [
			{ kind: 'reserve', at: t(0) }, { kind: 'start', at: t(25) }, { kind: 'park', at: t(40, 10) },
			{ kind: 'resume', at: t(50, 10) }, { kind: 'finish', at: t(62) }
		];
		assert.deepEqual(usageFromEvents(events), { reserve_total_min: 25, reserve_paid_min: 5, drive_min: 27, park_min: 10 });
		assert.equal(canApply('reserved', 'park'), false);
		assert.throws(() => usageFromEvents([{ kind: 'reserve', at: t(0) }, { kind: 'finish', at: t(1) }]));
	});
	it('допуск водителя', () => {
		const ok = { verification: 'verified', birth_date: '2000-05-01', license_issued_at: '2019-06-01', rating: 4.8 };
		assert.equal(checkDriver(ok, '2026-11-20').ok, true);
		assert.deepEqual(checkDriver({ ...ok, license_issued_at: '2024-06-01', birth_date: '2004-01-01' }, '2026-11-20', 'sport').reasons, ['возраст менее 23 лет', 'стаж менее 3 г.']);
	});
	it('маршрут заправщика не хуже жадного', () => {
		const cars = [[55.76, 37.62, 8], [55.8, 37.7, 18], [55.74, 37.58, 12], [55.72, 37.66, 24], [55.81, 37.52, 5]]
			.map(([lat, lon, fuel_level], i) => ({ car_id: i + 1, lat, lon, fuel_level, status: 'available' }));
		const selected = selectCarsForRefuel(cars);
		const route = planRoute([55.75, 37.6], selected);
		assert.equal(route.length, 5);
		assert.ok(routeLength([55.75, 37.6], route) <= routeLength([55.75, 37.6], selected) + 1e-9);
	});
});
