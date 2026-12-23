// Прикладной слой веб-сервиса: операции основного бизнес-процесса над БД.
import { one, query, rows, transaction } from './db.js';
import { checkFinishAllowed, haversineKm } from '$lib/core/geo.js';
import { chooseBestTariff, rub, surgeCoefficient, tariffCostKop } from '$lib/core/pricing.js';
import { checkDriver } from '$lib/core/eligibility.js';
import { canApply, MAX_RESERVE_MIN, usageFromEvents } from '$lib/core/tripFlow.js';
import { planRoute, routeLength, selectCarsForRefuel } from '$lib/core/service.js';
import { findNearestCars } from '$lib/core/search.js';

export class BusinessError extends Error {}

const CAR_COLUMNS = `c.car_id, c.plate, c.city_id, c.status, c.lat::float8 AS lat, c.lon::float8 AS lon,
	c.fuel_level, c.year, c.color, c.mileage_km, m.brand, m.model, m.car_class, m.body_type, m.seats,
	m.transmission, m.fuel_type, m.engine, m.image_url`;

// ---------------------------------------------------------------- справочники

export function listCities() {
	return rows(`SELECT city_id, name, region, center_lat::float8 AS lat, center_lon::float8 AS lon
	               FROM city ORDER BY city_id`);
}

export async function getCity(cityId) {
	return one(`SELECT city_id, name, region, center_lat::float8 AS lat, center_lon::float8 AS lon
	              FROM city WHERE city_id = $1`, [cityId]);
}

export function listTariffs(cityId, carClass = null) {
	return rows(
		`SELECT * FROM tariff WHERE city_id = $1 AND is_active AND ($2::text IS NULL OR car_class = $2)
		  ORDER BY car_class, kind, package_minutes NULLS FIRST`,
		[cityId, carClass]
	);
}

export function listZones(cityId) {
	return rows(`SELECT zone_id, name, kind, finish_fee, polygon FROM parking_zone WHERE city_id = $1 ORDER BY zone_id`, [
		cityId
	]);
}

// ---------------------------------------------------------------- автомобили

export function listCars(cityId) {
	return rows(`SELECT ${CAR_COLUMNS} FROM car c JOIN car_model m USING (model_id) WHERE c.city_id = $1`, [cityId]);
}

export function getCar(carId) {
	return one(`SELECT ${CAR_COLUMNS} FROM car c JOIN car_model m USING (model_id) WHERE c.car_id = $1`, [carId]);
}

/** Поиск ближайших свободных автомобилей (алгоритм из $lib/core/search.js). */
export async function searchCars({ cityId, lat, lon, carClass = null, minFuel = 0, radiusKm = 15, limit = 60 }) {
	const cars = await listCars(cityId);
	const minuteRates = Object.fromEntries(
		(await listTariffs(cityId)).filter((t) => t.kind === 'minute').map((t) => [t.car_class, t])
	);
	return findNearestCars(cars, lat, lon, { carClass, minFuel, radiusKm, limit }).map(({ distance, car }) => ({
		...car,
		distance_km: distance,
		drive_per_min: minuteRates[car.car_class]?.drive_per_min,
		park_per_min: minuteRates[car.car_class]?.park_per_min
	}));
}

// ---------------------------------------------------------------- клиенты

export function findCustomerByEmail(email) {
	return one(`SELECT * FROM customer WHERE lower(email) = lower($1)`, [email]);
}

export function getCustomer(customerId) {
	return one(
		`SELECT c.customer_id, c.email, c.full_name, c.phone, c.birth_date, c.license_number, c.license_issued_at,
		        c.verification, c.rating, c.home_city_id, c.created_at,
		        (SELECT count(*)::int FROM fine f WHERE f.customer_id = c.customer_id AND f.status = 'issued') AS unpaid_fines
		   FROM customer c WHERE c.customer_id = $1`,
		[customerId]
	);
}

export async function registerCustomer({ email, passwordHash, fullName, phone, birthDate, licenseNumber, licenseIssuedAt }) {
	// Демо: автоматическая проверка документов (в реальном процессе — оператор, см. BPMN)
	const draft = { verification: 'verified', birth_date: birthDate, license_issued_at: licenseIssuedAt, rating: 5 };
	const verification = checkDriver(draft, new Date()).ok ? 'verified' : 'rejected';
	try {
		return await one(
			`INSERT INTO customer (email, password_hash, full_name, phone, birth_date, license_number, license_issued_at,
			                       verification, home_city_id)
			 VALUES ($1, $2, $3, $4, $5, $6, $7, $8, 1) RETURNING customer_id, verification`,
			[email, passwordHash, fullName, phone, birthDate, licenseNumber, licenseIssuedAt, verification]
		);
	} catch (error) {
		if (isUniqueViolation(error)) throw new BusinessError('Пользователь с такой почтой, телефоном или ВУ уже существует');
		throw error;
	}
}

export function customerFines(customerId) {
	return rows(`SELECT fine_id, trip_id, kind, amount, status, issued_at FROM fine WHERE customer_id = $1 ORDER BY issued_at DESC`, [
		customerId
	]);
}

export async function payFine(customerId, fineId) {
	return transaction(async (q) => {
		const { rows: [fine] } = await q(
			`UPDATE fine SET status = 'paid' WHERE fine_id = $1 AND customer_id = $2 AND status = 'issued' RETURNING *`,
			[fineId, customerId]
		);
		if (!fine) throw new BusinessError('Штраф не найден или уже оплачен');
		await q(`INSERT INTO payment (trip_id, customer_id, amount, purpose, status) VALUES ($1, $2, $3, 'fine', 'paid')`, [
			fine.trip_id,
			customerId,
			fine.amount
		]);
	});
}

// ---------------------------------------------------------------- поездка

function isUniqueViolation(error) {
	return error?.code === '23505' || /duplicate key|ux_trip_active/i.test(error?.message ?? '');
}

/** Снять просроченные бронирования (выполняется «лениво» при обращении). */
export function expireStaleReservations() {
	return query(
		`WITH expired AS (
		   UPDATE trip SET status = 'expired', finished_at = now()
		    WHERE status = 'reserved' AND reserved_at < now() - make_interval(mins => $1)
		   RETURNING trip_id)
		 INSERT INTO trip_event (trip_id, kind) SELECT trip_id, 'expire' FROM expired`,
		[MAX_RESERVE_MIN]
	);
}

const TRIP_SELECT = `
	SELECT t.*, t.surge::float8 AS surge, ${CAR_COLUMNS.replace('c.status,', 'c.status AS car_status,')},
	       tr.name AS tariff_name, tr.kind AS tariff_kind, tr.drive_per_min, tr.park_per_min, tr.package_minutes,
	       tr.package_price, tr.km_included, tr.overrun_per_km, tr.free_reserve_min, z.name AS finish_zone_name
	  FROM trip t
	  JOIN car c USING (car_id)
	  JOIN car_model m USING (model_id)
	  JOIN tariff tr USING (tariff_id)
	  LEFT JOIN parking_zone z ON z.zone_id = t.finish_zone_id`;

const tariffOf = (trip) => ({
	tariff_id: trip.tariff_id,
	kind: trip.tariff_kind,
	name: trip.tariff_name,
	drive_per_min: trip.drive_per_min,
	park_per_min: trip.park_per_min,
	package_minutes: trip.package_minutes,
	package_price: trip.package_price,
	km_included: trip.km_included,
	overrun_per_km: trip.overrun_per_km,
	free_reserve_min: trip.free_reserve_min
});

export async function activeTrip(customerId) {
	await expireStaleReservations();
	const trip = await one(`${TRIP_SELECT} WHERE t.customer_id = $1 AND t.status IN ('reserved', 'driving', 'parked')`, [
		customerId
	]);
	if (!trip) return null;
	const events = await tripEvents(trip.trip_id);
	const usage = usageFromEvents(
		[...events, { kind: trip.status === 'reserved' ? 'cancel' : 'finish', at: new Date() }],
		trip.free_reserve_min
	);
	return {
		...trip,
		events,
		usage,
		running_cost: rub(tariffCostKop(tariffOf(trip), { ...usage, distance_km: 0 }, trip.surge))
	};
}

export function tripEvents(tripId) {
	return rows(`SELECT kind, occurred_at AS at FROM trip_event WHERE trip_id = $1 ORDER BY occurred_at, event_id`, [tripId]);
}

export function tripHistory(customerId, limit = 50) {
	return rows(`${TRIP_SELECT} WHERE t.customer_id = $1 ORDER BY t.reserved_at DESC LIMIT $2`, [customerId, limit]);
}

export async function reserve(customerId, carId, tariffId = null) {
	const customer = await getCustomer(customerId);
	const car = await getCar(carId);
	if (!car) throw new BusinessError('Автомобиль не найден');
	const check = checkDriver(customer, new Date(), car.car_class);
	if (!check.ok) throw new BusinessError(`Аренда недоступна: ${check.reasons.join(', ')}`);
	if (car.status !== 'available') throw new BusinessError('Автомобиль уже занят — выберите другой');

	const tariffs = await listTariffs(car.city_id, car.car_class);
	const tariff = tariffs.find((t) => t.tariff_id === Number(tariffId)) ?? tariffs.find((t) => t.kind === 'minute');
	const { rows: [stats] } = await query(
		`SELECT count(*) FILTER (WHERE status = 'available')::int AS available,
		        (SELECT count(*)::int FROM trip t JOIN car c2 USING (car_id)
		          WHERE c2.city_id = $1 AND t.status IN ('reserved','driving','parked')) AS active
		   FROM car WHERE city_id = $1`,
		[car.city_id]
	);
	const surge = surgeCoefficient(stats.available, stats.active + 1);
	try {
		return await transaction(async (q) => {
			const { rows: [trip] } = await q(
				`INSERT INTO trip (customer_id, car_id, tariff_id, surge, start_lat, start_lon)
				 VALUES ($1, $2, $3, $4, $5, $6) RETURNING trip_id`,
				[customerId, carId, tariff.tariff_id, surge, car.lat, car.lon]
			);
			await q(`INSERT INTO trip_event (trip_id, kind, lat, lon, fuel_level) VALUES ($1, 'reserve', $2, $3, $4)`, [
				trip.trip_id,
				car.lat,
				car.lon,
				car.fuel_level
			]);
			return trip;
		});
	} catch (error) {
		if (isUniqueViolation(error)) {
			throw new BusinessError('У вас уже есть активная поездка, или автомобиль только что забронировали');
		}
		throw error;
	}
}

const NEXT_STATUS = { start: 'driving', park: 'parked', resume: 'driving', cancel: 'cancelled' };

/** Переход состояния поездки (кроме завершения). */
export async function transition(customerId, action) {
	const trip = await activeTrip(customerId);
	if (!trip) throw new BusinessError('Нет активной поездки');
	if (!canApply(trip.status, action)) throw new BusinessError('Это действие сейчас недоступно');
	await transaction(async (q) => {
		await q(
			`UPDATE trip SET status = $2::varchar,
			        started_at = CASE WHEN $2::varchar = 'driving' AND started_at IS NULL THEN now() ELSE started_at END,
			        finished_at = CASE WHEN $2::varchar = 'cancelled' THEN now() ELSE finished_at END
			  WHERE trip_id = $1`,
			[trip.trip_id, NEXT_STATUS[action]]
		);
		await q(`INSERT INTO trip_event (trip_id, kind, lat, lon) VALUES ($1, $2, $3, $4)`, [
			trip.trip_id,
			action,
			trip.lat,
			trip.lon
		]);
	});
}

/** Завершение поездки: проверка зоны, расчёт минут по журналу, тарификация, оплата. */
export async function finish(customerId, { lat, lon, distanceKm }) {
	const trip = await activeTrip(customerId);
	if (!trip) throw new BusinessError('Нет активной поездки');
	if (!canApply(trip.status, 'finish')) throw new BusinessError('Поездку можно завершить только после начала');

	const zones = await listZones(trip.city_id);
	const check = checkFinishAllowed(lat, lon, zones);
	if (!check.allowed) {
		throw new BusinessError(
			check.zone ? `Завершение запрещено: «${check.zone.name}»` : 'Завершение возможно только в зоне обслуживания'
		);
	}
	const now = new Date();
	const usage = usageFromEvents([...trip.events, { kind: 'finish', at: now }], trip.free_reserve_min);
	const distance = Number.isFinite(distanceKm)
		? Math.round(distanceKm * 10) / 10
		: Math.round(haversineKm(trip.start_lat, trip.start_lon, lat, lon) * 1.3 * 10) / 10;
	const full = { ...usage, distance_km: distance };
	const costKop = tariffCostKop(tariffOf(trip), full, trip.surge) + Math.round(check.fee * 100);
	const cost = rub(costKop);
	const fuelUsed = Math.min(trip.fuel_level, Math.round(distance / 6));

	await transaction(async (q) => {
		await q(
			`UPDATE trip SET status = 'finished', finished_at = $2, end_lat = $3, end_lon = $4, finish_zone_id = $5,
			        distance_km = $6, reserve_paid_min = $7, drive_min = $8, park_min = $9, cost = $10
			  WHERE trip_id = $1`,
			[trip.trip_id, now, lat, lon, check.zone.zone_id, distance, usage.reserve_paid_min, usage.drive_min,
				usage.park_min, cost]
		);
		await q(`INSERT INTO trip_event (trip_id, kind, occurred_at, lat, lon, fuel_level) VALUES ($1, 'finish', $2, $3, $4, $5)`,
			[trip.trip_id, now, lat, lon, trip.fuel_level - fuelUsed]);
		await q(`UPDATE car SET fuel_level = fuel_level - $2 WHERE car_id = $1`, [trip.car_id, fuelUsed]);
		await q(`INSERT INTO payment (trip_id, customer_id, amount, purpose, status) VALUES ($1, $2, $3, 'trip', 'paid')`, [
			trip.trip_id,
			customerId,
			Math.max(cost, 0.01)
		]);
		if (fuelUsed > 0 && trip.fuel_level - fuelUsed < 25) {
			await q(`INSERT INTO service_task (car_id, kind, priority) VALUES ($1, 'refuel', $2)`, [
				trip.car_id,
				trip.fuel_level - fuelUsed < 10 ? 1 : 3
			]);
		}
	});
	return { tripId: trip.trip_id, cost, fee: check.fee, zone: check.zone.name, usage: full };
}

/** Демо-режим: «промотать» время активной поездки назад на N минут. */
export async function fastForward(customerId, minutes) {
	const trip = await activeTrip(customerId);
	if (!trip) throw new BusinessError('Нет активной поездки');
	const shift = Math.max(1, Math.min(240, Number(minutes) || 0));
	await transaction(async (q) => {
		await q(
			`UPDATE trip SET reserved_at = reserved_at - make_interval(mins => $2),
			        started_at = started_at - make_interval(mins => $2) WHERE trip_id = $1`,
			[trip.trip_id, shift]
		);
		await q(`UPDATE trip_event SET occurred_at = occurred_at - make_interval(mins => $2) WHERE trip_id = $1`, [
			trip.trip_id,
			shift
		]);
	});
}

/** Оценка стоимости поездки по всем тарифам класса и выбор выгодного. */
export async function estimate(cityId, carClass, usage) {
	const tariffs = await listTariffs(cityId, carClass);
	const quotes = tariffs.map((t) => ({ ...t, cost: rub(tariffCostKop(t, usage)) }));
	const best = chooseBestTariff(tariffs, usage);
	return { quotes, bestTariffId: best?.tariff.tariff_id ?? null };
}

// ---------------------------------------------------------------- аналитика

export async function fleetDashboard(cityId) {
	const city = await getCity(cityId);
	const cars = await listCars(cityId);
	const byStatus = await rows(
		`SELECT status, count(*)::int AS n FROM car WHERE city_id = $1 GROUP BY status ORDER BY status`,
		[cityId]
	);
	const revenue = await rows(
		`SELECT car_class, sum(trips)::int AS trips, sum(revenue)::float8 AS revenue,
		        sum(rented_minutes)::int AS minutes, round(sum(revenue) / nullif(sum(trips), 0), 2)::float8 AS avg_check
		   FROM v_daily_revenue WHERE city_id = $1 AND day >= current_date - 30
		  GROUP BY car_class ORDER BY revenue DESC`,
		[cityId]
	);
	const daily = await rows(
		`SELECT day, sum(revenue)::float8 AS revenue, sum(trips)::int AS trips
		   FROM v_daily_revenue WHERE city_id = $1 AND day >= current_date - 30 GROUP BY day ORDER BY day`,
		[cityId]
	);
	const usedMinutes = revenue.reduce((s, r) => s + r.minutes, 0);
	const utilization = cars.length ? usedMinutes / (cars.length * 30 * 24 * 60) : 0;
	const depot = [city.lat, city.lon];
	const toRefuel = selectCarsForRefuel(cars).slice(0, 15);
	const route = planRoute(depot, toRefuel);
	return {
		city,
		carsTotal: cars.length,
		byStatus,
		revenue,
		daily,
		utilization,
		refuel: { depot, stops: route, lengthKm: Math.round(routeLength(depot, route) * 100) / 100 }
	};
}
