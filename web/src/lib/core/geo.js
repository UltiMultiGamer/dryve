// Геометрия: расстояние на сфере и принадлежность точки многоугольнику.
// Порт процедурной реализации (python/dryve_core/geo.py) для веб-слоя.

const EARTH_RADIUS_KM = 6371.0088;
export const ZONE_PRIORITY = { forbidden: 0, paid: 1, finish: 2 };

const rad = (deg) => (deg * Math.PI) / 180;

/** Расстояние по формуле гаверсинусов, км. O(1). */
export function haversineKm(lat1, lon1, lat2, lon2) {
	const dPhi = rad(lat2 - lat1);
	const dLambda = rad(lon2 - lon1);
	const a = Math.sin(dPhi / 2) ** 2 + Math.cos(rad(lat1)) * Math.cos(rad(lat2)) * Math.sin(dLambda / 2) ** 2;
	return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
}

function onSegment(py, px, ay, ax, by, bx, eps = 1e-12) {
	const cross = (bx - ax) * (py - ay) - (by - ay) * (px - ax);
	if (Math.abs(cross) > eps) return false;
	return (
		Math.min(ax, bx) - eps <= px && px <= Math.max(ax, bx) + eps &&
		Math.min(ay, by) - eps <= py && py <= Math.max(ay, by) + eps
	);
}

/** Трассировка луча. polygon — массив [lat, lon]. O(V). */
export function pointInPolygon(lat, lon, polygon) {
	if (polygon.length < 3) throw new Error('многоугольник должен содержать не менее трёх вершин');
	let inside = false;
	for (let i = 0, j = polygon.length - 1; i < polygon.length; j = i++) {
		const [yi, xi] = polygon[i];
		const [yj, xj] = polygon[j];
		if (onSegment(lat, lon, yi, xi, yj, xj)) return true;
		if (yi > lat !== yj > lat) {
			const xCross = ((xj - xi) * (lat - yi)) / (yj - yi) + xi;
			if (lon < xCross) inside = !inside;
		}
	}
	return inside;
}

/** Зона с наивысшим приоритетом, содержащая точку. O(Z·V). */
export function findZone(lat, lon, zones) {
	let best = null;
	for (const zone of zones) {
		if (!pointInPolygon(lat, lon, zone.polygon)) continue;
		if (!best || ZONE_PRIORITY[zone.kind] < ZONE_PRIORITY[best.kind]) best = zone;
	}
	return best;
}

/** Проверка места завершения поездки. */
export function checkFinishAllowed(lat, lon, zones) {
	const zone = findZone(lat, lon, zones);
	if (!zone || zone.kind === 'forbidden') return { allowed: false, zone, fee: 0 };
	return { allowed: true, zone, fee: zone.kind === 'paid' ? Number(zone.finish_fee) : 0 };
}
