import { attempt, requireUser } from '$lib/server/guard.js';
import { activeTrip, fastForward, finish, listZones, transition } from '$lib/server/repo.js';

export async function load({ locals, url }) {
	const customerId = requireUser(locals, url);
	const trip = await activeTrip(customerId);
	return { trip, zones: trip ? await listZones(trip.city_id) : [] };
}

const step = (action) => async ({ locals, url }) => {
	const customerId = requireUser(locals, url);
	return attempt(async () => {
		await transition(customerId, action);
		return { ok: true };
	});
};

export const actions = {
	start: step('start'),
	park: step('park'),
	resume: step('resume'),
	cancel: step('cancel'),
	forward: async ({ request, locals, url }) => {
		const customerId = requireUser(locals, url);
		const minutes = Number((await request.formData()).get('minutes'));
		return attempt(async () => {
			await fastForward(customerId, minutes);
			return { ok: true };
		});
	},
	finish: async ({ request, locals, url }) => {
		const customerId = requireUser(locals, url);
		const form = await request.formData();
		const distance = form.get('distance');
		return attempt(async () => ({
			invoice: await finish(customerId, {
				lat: Number(form.get('lat')),
				lon: Number(form.get('lon')),
				distanceKm: distance === '' || distance === null ? undefined : Number(distance)
			})
		}));
	}
};
