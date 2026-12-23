import { haversineKm } from './geo.js';

/**
 * Ближайшие свободные автомобили. Фильтр + расстояние O(n), сортировка кандидатов
 * в радиусе O(m log m), m ≤ n. Для небольших выборок это проще кучи и даёт тот же результат.
 */
export function findNearestCars(cars, lat, lon, { radiusKm = 3, limit = 10, carClass = null, minFuel = 0 } = {}) {
	if (limit <= 0) return [];
	const candidates = [];
	for (const car of cars) {
		if (car.status !== 'available') continue;
		if (carClass && car.car_class !== carClass) continue;
		if (car.fuel_level < minFuel) continue;
		const distance = Math.round(haversineKm(lat, lon, car.lat, car.lon) * 1000) / 1000;
		if (distance <= radiusKm) candidates.push({ distance, car });
	}
	candidates.sort((a, b) => a.distance - b.distance || a.car.car_id - b.car.car_id);
	return candidates.slice(0, limit);
}

export function walkingMinutes(distanceKm, speedKmh = 4.5) {
	return Math.max(1, Math.ceil((distanceKm / speedKmh) * 60));
}
