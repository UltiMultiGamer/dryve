import { rows } from '$lib/server/db.js';

export async function load() {
	const cities = await rows(
		`SELECT ci.city_id, ci.name, ci.region,
		        count(c.car_id) FILTER (WHERE c.status = 'available')::int AS available,
		        min(t.drive_per_min) FILTER (WHERE t.kind = 'minute')::float8 AS from_price
		   FROM city ci
		   LEFT JOIN car c ON c.city_id = ci.city_id
		   LEFT JOIN tariff t ON t.city_id = ci.city_id
		  GROUP BY ci.city_id ORDER BY ci.city_id`
	);
	const models = await rows(
		`SELECT DISTINCT ON (car_class) car_class, brand, model, image_url FROM car_model ORDER BY car_class, model_id`
	);
	return { cities, models };
}
