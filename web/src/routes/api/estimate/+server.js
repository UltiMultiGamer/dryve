import { json } from '@sveltejs/kit';
import { estimate } from '$lib/server/repo.js';

/** GET /api/estimate?city=1&class=economy&min=170&wait=10&km=65 — стоимость по всем тарифам и лучший тариф. */
export async function GET({ url }) {
	const n = (key) => Math.max(0, Number(url.searchParams.get(key)) || 0);
	const usage = { reserve_paid_min: 0, drive_min: n('min'), park_min: n('wait'), distance_km: n('km') };
	const result = await estimate(Number(url.searchParams.get('city')) || 1, url.searchParams.get('class') ?? 'economy', usage);
	return json({ usage, ...result });
}
