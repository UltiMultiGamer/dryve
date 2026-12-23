import { error, redirect } from '@sveltejs/kit';
import { attempt, requireUser } from '$lib/server/guard.js';
import { estimate, getCar, reserve } from '$lib/server/repo.js';

export async function load({ params, url }) {
	const car = await getCar(Number(params.id));
	if (!car) error(404, 'Автомобиль не найден');
	const usage = {
		reserve_paid_min: 0,
		drive_min: Math.max(1, Math.min(2880, Number(url.searchParams.get('min')) || 30)),
		park_min: Math.max(0, Math.min(2880, Number(url.searchParams.get('wait')) || 0)),
		distance_km: Math.max(0, Math.min(2000, Number(url.searchParams.get('km')) || 15))
	};
	return { car, usage, ...(await estimate(car.city_id, car.car_class, usage)) };
}

export const actions = {
	reserve: async ({ request, locals, url, params }) => {
		const customerId = requireUser(locals, url);
		const tariffId = (await request.formData()).get('tariffId');
		const result = await attempt(() => reserve(customerId, Number(params.id), tariffId));
		if (result?.status === 400) return result;
		redirect(303, '/trip');
	}
};
