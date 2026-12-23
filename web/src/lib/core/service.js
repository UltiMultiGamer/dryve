import { haversineKm } from './geo.js';

export function refuelPriority(fuel) {
	if (fuel < 10) return 1;
	if (fuel < 15) return 2;
	if (fuel < 20) return 3;
	return 4;
}

export function selectCarsForRefuel(cars, threshold = 25) {
	return cars
		.filter((c) => (c.status === 'available' || c.status === 'service') && c.fuel_level < threshold)
		.map((c) => ({ ...c, priority: refuelPriority(c.fuel_level) }))
		.sort((a, b) => a.priority - b.priority || a.fuel_level - b.fuel_level || a.car_id - b.car_id);
}

export function routeLength(start, points) {
	let total = 0;
	let [lat, lon] = start;
	for (const p of points) {
		total += haversineKm(lat, lon, p.lat, p.lon);
		[lat, lon] = [p.lat, p.lon];
	}
	return total;
}

/** «Ближайший сосед» O(n²) + улучшение 2-opt O(n²) на проход. */
export function planRoute(start, points, maxPasses = 50) {
	const remaining = [...points];
	const route = [];
	let [lat, lon] = start;
	while (remaining.length) {
		let best = 0;
		let bestD = Infinity;
		remaining.forEach((p, i) => {
			const d = haversineKm(lat, lon, p.lat, p.lon);
			if (d < bestD) [best, bestD] = [i, d];
		});
		const next = remaining.splice(best, 1)[0];
		route.push(next);
		[lat, lon] = [next.lat, next.lon];
	}
	const at = (i) => (i < 0 ? { lat: start[0], lon: start[1] } : route[i]);
	const d = (a, b) => haversineKm(a.lat, a.lon, b.lat, b.lon);
	for (let pass = 0; pass < maxPasses; pass++) {
		let improved = false;
		for (let i = 0; i < route.length - 1; i++) {
			for (let j = i + 1; j < route.length; j++) {
				let delta = d(at(i - 1), at(j)) - d(at(i - 1), at(i));
				if (j + 1 < route.length) delta += d(at(i), at(j + 1)) - d(at(j), at(j + 1));
				if (delta < -1e-9) {
					const reversed = route.slice(i, j + 1).reverse();
					route.splice(i, reversed.length, ...reversed);
					improved = true;
				}
			}
		}
		if (!improved) break;
	}
	return route;
}
