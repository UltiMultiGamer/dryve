import { readSession } from '$lib/server/auth.js';

export async function handle({ event, resolve }) {
	event.locals.customerId = readSession(event.cookies);
	return resolve(event);
}
