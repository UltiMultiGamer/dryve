import { json } from '@sveltejs/kit';
import { getCity, searchCars } from '$lib/server/repo.js';

/** GET /api/cars?city=1&lat=55.75&lon=37.61&class=economy&fuel=25&radius=3&limit=10 */
export async function GET({ url }) {
	const city = await getCity(Number(url.searchParams.get('city')) || 1);
	if (!city) return json({ message: 'Город не найден' }, { status: 404 });
	const num = (key, fallback) => (url.searchParams.has(key) ? Number(url.searchParams.get(key)) : fallback);
	const items = await searchCars({
		cityId: city.city_id,
		lat: num('lat', city.lat),
		lon: num('lon', city.lon),
		carClass: url.searchParams.get('class'),
		minFuel: num('fuel', 0),
		radiusKm: num('radius', 3),
		limit: Math.min(100, num('limit', 10))
	});
	return json({ city: city.name, items });
}
