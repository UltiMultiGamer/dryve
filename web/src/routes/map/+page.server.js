import { redirect } from '@sveltejs/kit';
import { attempt, requireUser } from '$lib/server/guard.js';
import { getCity, listCities, listZones, reserve, searchCars } from '$lib/server/repo.js';

const CLASSES = ['economy', 'comfort', 'premium', 'sport'];

export async function load({ url }) {
	const cities = await listCities();
	const cityId = Number(url.searchParams.get('city')) || 1;
	const city = (await getCity(cityId)) ?? cities[0];
	const lat = Number(url.searchParams.get('lat')) || city.lat;
	const lon = Number(url.searchParams.get('lon')) || city.lon;
	const carClass = CLASSES.includes(url.searchParams.get('class')) ? url.searchParams.get('class') : null;
	const minFuel = Math.max(0, Math.min(100, Number(url.searchParams.get('fuel')) || 0));
	const radiusKm = Math.max(0.5, Math.min(30, Number(url.searchParams.get('radius')) || 10));
	const [cars, zones] = await Promise.all([
		searchCars({ cityId: city.city_id, lat, lon, carClass, minFuel, radiusKm }),
		listZones(city.city_id)
	]);
	return { cities, city, me: [lat, lon], cars, zones, filters: { carClass, minFuel, radiusKm } };
}

export const actions = {
	reserve: async ({ request, locals, url }) => {
		const customerId = requireUser(locals, url);
		const form = await request.formData();
		const result = await attempt(() => reserve(customerId, Number(form.get('carId')), form.get('tariffId')));
		if (result?.status === 400) return result;
		redirect(303, '/trip');
	}
};
