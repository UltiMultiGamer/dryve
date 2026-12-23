// Тарификация в целых единицах (1/10000 копейки), чтобы результат совпадал
// с Decimal (Python) и BigDecimal (Java) до копейки. Проверяется общими
// тестовыми сценариями testdata/pricing_cases.json.

const kop = (rub) => Math.round(Number(rub) * 100);
const SCALE = 10000; // единиц на копейку

function roundHalfUp(units) {
	return Math.floor((units + SCALE / 2) / SCALE);
}

/** Копейки -> строка рублей «1234.50». */
export function formatRub(kopecks) {
	const sign = kopecks < 0 ? '-' : '';
	const abs = Math.abs(kopecks);
	return `${sign}${Math.floor(abs / 100)}.${String(abs % 100).padStart(2, '0')}`;
}

export function rub(kopecks) {
	return Number(formatRub(kopecks));
}

/** Стоимость по тарифу в копейках. usage: {reserve_paid_min, drive_min, park_min, distance_km}. */
export function tariffCostKop(tariff, usage, surge = 1) {
	const s = Math.round(Number(surge) * 100); // коэффициент ×100
	const drive = kop(tariff.drive_per_min);
	const park = kop(tariff.park_per_min);
	if (tariff.kind === 'minute') {
		const base = usage.reserve_paid_min * park + usage.drive_min * drive + usage.park_min * park;
		return roundHalfUp(base * s * 100);
	}
	if (tariff.kind === 'package') {
		const used = usage.drive_min + usage.park_min;
		const overtime = Math.max(0, used - tariff.package_minutes);
		const km100 = Math.round(Number(usage.distance_km) * 100);
		const overrun100 = Math.max(0, km100 - tariff.km_included * 100);
		const units =
			kop(tariff.package_price) * SCALE +
			overtime * drive * s * 100 +
			overrun100 * kop(tariff.overrun_per_km) * 100 +
			usage.reserve_paid_min * park * s * 100;
		return roundHalfUp(units);
	}
	throw new Error(`неизвестный вид тарифа: ${tariff.kind}`);
}

/** Тариф с минимальной стоимостью; при равенстве — меньший id. O(T). */
export function chooseBestTariff(tariffs, usage, surge = 1) {
	let best = null;
	for (const tariff of tariffs) {
		const cost = tariffCostKop(tariff, usage, surge);
		if (!best || cost < best.cost || (cost === best.cost && tariff.tariff_id < best.tariff.tariff_id)) {
			best = { tariff, cost };
		}
	}
	return best;
}

/** Коэффициент спроса (как в Python и Java). */
export function surgeCoefficient(availableCars, activeRequests, base = 1.0, step = 0.1, cap = 2.0) {
	if (availableCars <= 0) return cap;
	const ratio = activeRequests / availableCars;
	if (ratio <= 1) return base;
	const steps = Math.floor((ratio - 1) / 0.5) + 1;
	return Math.round(Math.min(cap, base + steps * step) * 100) / 100;
}
