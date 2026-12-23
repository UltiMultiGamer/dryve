// Проверка допуска водителя (те же правила, что в Python и Java).

export function fullYears(start, today) {
	const a = new Date(start);
	const b = new Date(today);
	let years = b.getFullYear() - a.getFullYear();
	if (b.getMonth() < a.getMonth() || (b.getMonth() === a.getMonth() && b.getDate() < a.getDate())) years -= 1;
	return years;
}

export function checkDriver(customer, today, carClass = 'economy') {
	const premium = carClass === 'premium' || carClass === 'sport';
	const minAge = premium ? 23 : 19;
	const minExp = premium ? 3 : 1;
	const reasons = [];
	if (customer.verification !== 'verified') reasons.push('документы не подтверждены');
	if (fullYears(customer.birth_date, today) < minAge) reasons.push(`возраст менее ${minAge} лет`);
	if (!customer.license_issued_at) reasons.push('нет водительского удостоверения');
	else if (fullYears(customer.license_issued_at, today) < minExp) reasons.push(`стаж менее ${minExp} г.`);
	if (Number(customer.rating ?? 5) < 3.5) reasons.push('рейтинг ниже 3.5');
	if (Number(customer.unpaid_fines ?? 0) > 0) reasons.push('есть неоплаченные штрафы');
	return { ok: reasons.length === 0, reasons };
}
