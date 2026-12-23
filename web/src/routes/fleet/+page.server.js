import { fleetDashboard, listCities, listZones } from '$lib/server/repo.js';

export async function load({ url }) {
	const cityId = Number(url.searchParams.get('city')) || 1;
	const [cities, dashboard, zones] = await Promise.all([listCities(), fleetDashboard(cityId), listZones(cityId)]);
	return { cities, cityId, zones, ...dashboard };
}
