import { activeTrip, getCustomer } from '$lib/server/repo.js';

export async function load({ locals }) {
	if (!locals.customerId) return { user: null, activeTripStatus: null };
	const customer = await getCustomer(locals.customerId);
	if (!customer) return { user: null, activeTripStatus: null };
	const trip = await activeTrip(customer.customer_id);
	return {
		user: { id: customer.customer_id, name: customer.full_name, email: customer.email },
		activeTripStatus: trip?.status ?? null
	};
}
