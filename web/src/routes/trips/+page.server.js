import { requireUser } from '$lib/server/guard.js';
import { tripHistory } from '$lib/server/repo.js';

export async function load({ locals, url }) {
	const trips = await tripHistory(requireUser(locals, url));
	const finished = trips.filter((t) => t.status === 'finished');
	return {
		trips,
		totals: {
			count: finished.length,
			spent: finished.reduce((s, t) => s + Number(t.cost), 0),
			km: finished.reduce((s, t) => s + Number(t.distance_km), 0),
			minutes: finished.reduce((s, t) => s + t.drive_min + t.park_min, 0)
		}
	};
}
