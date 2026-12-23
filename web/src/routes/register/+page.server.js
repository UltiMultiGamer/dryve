import { fail, redirect } from '@sveltejs/kit';
import { createSession, hashPassword } from '$lib/server/auth.js';
import { BusinessError, registerCustomer } from '$lib/server/repo.js';

export const actions = {
	default: async ({ request, cookies, url }) => {
		const f = Object.fromEntries(await request.formData());
		const values = { ...f, password: undefined };
		if (String(f.password ?? '').length < 6) return fail(400, { ...values, error: 'Пароль — не менее 6 символов' });
		if (!/^\+?\d{10,15}$/.test(String(f.phone ?? '').replace(/[\s()-]/g, ''))) {
			return fail(400, { ...values, error: 'Укажите телефон в формате +79991234567' });
		}
		let created;
		try {
			created = await registerCustomer({
				email: String(f.email).trim(),
				passwordHash: hashPassword(String(f.password)),
				fullName: String(f.fullName).trim(),
				phone: String(f.phone).replace(/[\s()-]/g, ''),
				birthDate: f.birthDate,
				licenseNumber: String(f.licenseNumber).replace(/\s/g, ''),
				licenseIssuedAt: f.licenseIssuedAt
			});
		} catch (error) {
			if (error instanceof BusinessError) return fail(400, { ...values, error: error.message });
			throw error;
		}
		createSession(cookies, created.customer_id, url.protocol === 'https:');
		redirect(303, '/profile?welcome=1');
	}
};
