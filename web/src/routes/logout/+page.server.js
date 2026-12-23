import { redirect } from '@sveltejs/kit';
import { clearSession } from '$lib/server/auth.js';

export const actions = {
	default: ({ cookies }) => {
		clearSession(cookies);
		redirect(303, '/');
	}
};

export function load() {
	redirect(303, '/');
}
