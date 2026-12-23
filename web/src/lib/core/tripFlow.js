// Конечный автомат поездки и подсчёт минут по журналу событий.

export const TRANSITIONS = {
	reserved: { start: 'driving', cancel: 'cancelled', expire: 'expired' },
	driving: { park: 'parked', finish: 'finished' },
	parked: { resume: 'driving', finish: 'finished' }
};

export const ACTIVE_STATES = ['reserved', 'driving', 'parked'];
export const MAX_RESERVE_MIN = 40;

const SEGMENT = { reserve: 'reserve', start: 'drive', resume: 'drive', park: 'park' };

export function canApply(state, event) {
	return Boolean(TRANSITIONS[state]?.[event]);
}

export function nextState(state, event) {
	const next = TRANSITIONS[state]?.[event];
	if (!next) throw new Error(`недопустимый переход: ${state} --${event}-->`);
	return next;
}

/** events: [{kind, at: Date}] — первый всегда reserve. O(E). */
export function usageFromEvents(events, freeReserveMin = 20) {
	if (!events.length || events[0].kind !== 'reserve') throw new Error('журнал должен начинаться с reserve');
	let state = 'reserved';
	for (const e of events.slice(1)) state = nextState(state, e.kind);
	const seconds = { reserve: 0, drive: 0, park: 0 };
	for (let i = 0; i + 1 < events.length; i++) {
		const kind = SEGMENT[events[i].kind];
		if (kind) seconds[kind] += (new Date(events[i + 1].at) - new Date(events[i].at)) / 1000;
	}
	const reserveMin = Math.ceil(seconds.reserve / 60);
	return {
		reserve_total_min: reserveMin,
		reserve_paid_min: Math.max(0, reserveMin - freeReserveMin),
		drive_min: Math.ceil(seconds.drive / 60),
		park_min: Math.ceil(seconds.park / 60)
	};
}
