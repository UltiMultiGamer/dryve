import { fail, redirect } from '@sveltejs/kit';
import { createSession, verifyPassword } from '$lib/server/auth.js';
import { findCustomerByEmail } from '$lib/server/repo.js';

const safeNext = (value) => (value && value.startsWith('/') && !value.startsWith('//') ? value : '/map');

export function load({ locals, url }) {
	if (locals.customerId) redirect(303, safeNext(url.searchParams.get('next')));
	return { next: safeNext(url.searchParams.get('next')) };
}

export const actions = {
	default: async ({ request, cookies, url }) => {
		const form = await request.formData();
		const email = String(form.get('email') ?? '').trim();
		const password = String(form.get('password') ?? '');
		const customer = email ? await findCustomerByEmail(email) : null;
		if (!customer || !verifyPassword(password, customer.password_hash)) {
			return fail(400, { email, error: 'Неверная почта или пароль' });
		}
		createSession(cookies, customer.customer_id, url.protocol === 'https:');
		redirect(303, safeNext(String(form.get('next') ?? '')));
	}
};
