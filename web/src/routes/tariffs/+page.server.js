import { listCities, listTariffs, listZones } from '$lib/server/repo.js';

export async function load({ url }) {
	const cities = await listCities();
	const cityId = Number(url.searchParams.get('city')) || 1;
	return { cities, cityId, tariffs: await listTariffs(cityId), zones: await listZones(cityId) };
}
