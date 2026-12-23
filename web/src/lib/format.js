export const CLASS_LABEL = { economy: 'Эконом', comfort: 'Комфорт', premium: 'Премиум', sport: 'Спорт' };
export const STATUS_LABEL = {
	reserved: 'Забронирован',
	driving: 'В пути',
	parked: 'Ожидание',
	finished: 'Завершена',
	cancelled: 'Отменена',
	expired: 'Бронь истекла'
};
export const STATUS_TONE = {
	reserved: 'info',
	driving: 'ok',
	parked: 'warn',
	finished: '',
	cancelled: 'bad',
	expired: 'bad'
};
export const CAR_STATUS_LABEL = {
	available: 'Свободен',
	reserved: 'Забронирован',
	in_trip: 'В поездке',
	service: 'Обслуживание',
	offline: 'Не на связи'
};
export const ZONE_LABEL = { finish: 'Завершение разрешено', forbidden: 'Запрещено', paid: 'Платное завершение' };

const rubFmt = new Intl.NumberFormat('ru-RU', { style: 'currency', currency: 'RUB', maximumFractionDigits: 2 });
export const money = (value) => rubFmt.format(Number(value ?? 0));
export const perMin = (value) => `${Number(value).toLocaleString('ru-RU', { minimumFractionDigits: 2 })} ₽/мин`;
export const km = (value) => `${Number(value).toLocaleString('ru-RU', { maximumFractionDigits: 1 })} км`;
export const dateTime = (value) =>
	value ? new Date(value).toLocaleString('ru-RU', { dateStyle: 'short', timeStyle: 'short' }) : '—';
export const minutes = (value) => {
	const m = Number(value ?? 0);
	return m >= 60 ? `${Math.floor(m / 60)} ч ${m % 60} мин` : `${m} мин`;
};
export const EVENT_LABEL = {
	reserve: 'Бронирование',
	start: 'Начало поездки',
	park: 'Ожидание',
	resume: 'Продолжение поездки',
	finish: 'Завершение',
	cancel: 'Отмена брони',
	expire: 'Бронь истекла'
};
