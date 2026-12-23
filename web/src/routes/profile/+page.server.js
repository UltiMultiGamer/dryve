import { attempt, requireUser } from '$lib/server/guard.js';
import { customerFines, getCustomer, payFine } from '$lib/server/repo.js';
import { checkDriver } from '$lib/core/eligibility.js';

export async function load({ locals, url }) {
	const customer = await getCustomer(requireUser(locals, url));
	const today = new Date();
	const access = ['economy', 'comfort', 'premium', 'sport'].map((cls) => [cls, checkDriver(customer, today, cls)]);
	return { customer, fines: await customerFines(customer.customer_id), access, welcome: url.searchParams.has('welcome') };
}

export const actions = {
	payFine: async ({ request, locals, url }) => {
		const customerId = requireUser(locals, url);
		const fineId = Number((await request.formData()).get('fineId'));
		return attempt(async () => {
			await payFine(customerId, fineId);
			return { paid: true };
		});
	}
};
