import { fail, redirect } from '@sveltejs/kit';
import { BusinessError } from './repo.js';

export function requireUser(locals, url) {
	if (!locals.customerId) redirect(303, `/login?next=${encodeURIComponent(url.pathname + url.search)}`);
	return locals.customerId;
}

/** Выполнить действие и превратить бизнес-ошибку в ответ формы. */
export async function attempt(fn) {
	try {
		return await fn();
	} catch (error) {
		if (error instanceof BusinessError) return fail(400, { error: error.message });
		throw error;
	}
}
