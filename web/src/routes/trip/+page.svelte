<script>
	import { enhance } from '$app/forms';
	import { invalidateAll } from '$app/navigation';
	import { onMount } from 'svelte';
	import MapView from '$lib/components/MapView.svelte';
	import { checkFinishAllowed, haversineKm } from '$lib/core/geo.js';
	import { CLASS_LABEL, EVENT_LABEL, STATUS_LABEL, STATUS_TONE, ZONE_LABEL, dateTime, km, minutes, money, perMin } from '$lib/format.js';

	let { data, form } = $props();
	let trip = $derived(data.trip);
	let picked = $state(null);
	let distance = $state('');

	let target = $derived(picked ?? (trip ? [trip.lat, trip.lon] : null));
	let check = $derived(target ? checkFinishAllowed(target[0], target[1], data.zones) : null);
	let autoKm = $derived(trip && target ? Math.round(haversineKm(trip.start_lat ?? trip.lat, trip.start_lon ?? trip.lon, target[0], target[1]) * 1.3 * 10) / 10 : 0);

	const presets = {
		1: [['Тверская ул.', 55.7652, 37.6050], ['Красная площадь', 55.7539, 37.6208], ['Шереметьево', 55.9726, 37.4146], ['Химки (за МКАД)', 55.8970, 37.4297]],
		2: [['Невский пр.', 59.9343, 30.3351], ['Пулково', 59.8003, 30.2625], ['Пушкин (за КАД)', 59.7146, 30.3961]],
		3: [['Кремлёвская ул.', 55.7964, 49.1103], ['Аэропорт Казань', 55.6062, 49.2787]]
	};

	const reserveLeft = $derived(trip?.status === 'reserved' ? Math.max(0, trip.free_reserve_min - trip.usage.reserve_total_min) : 0);

	onMount(() => {
		const id = setInterval(() => trip && invalidateAll(), 30000);
		return () => clearInterval(id);
	});
</script>

<svelte:head><title>Текущая поездка — Dryve</title></svelte:head>

{#if form?.invoice}
	<section class="surface panel invoice">
		<div class="inv-head">
			<i class="bi bi-check-circle-fill"></i>
			<h1>Поездка завершена</h1>
			<p class="muted">Оплата списана с привязанной карты</p>
		</div>
		<div class="total"><span>Итого</span><b class="total-sum">{money(form.invoice.cost)}</b></div>
		<dl class="lines">
			<div><dt>В пути</dt><dd>{minutes(form.invoice.usage.drive_min)}</dd></div>
			<div><dt>Ожидание</dt><dd>{minutes(form.invoice.usage.park_min)}</dd></div>
			<div><dt>Платная бронь</dt><dd>{minutes(form.invoice.usage.reserve_paid_min)}</dd></div>
			<div><dt>Пробег</dt><dd>{km(form.invoice.usage.distance_km)}</dd></div>
			<div><dt>Зона завершения</dt><dd>{form.invoice.zone}</dd></div>
			{#if form.invoice.fee}<div><dt>Сбор за зону</dt><dd>{money(form.invoice.fee)}</dd></div>{/if}
		</dl>
		<div class="cta-bar inv-actions">
			<a class="btn btn-secondary grow" href="/trips">История</a>
			<a class="btn btn-primary grow" href="/map">Найти машину</a>
		</div>
	</section>
{:else if !trip}
	<section class="surface panel empty">
		<h1>Нет активной поездки</h1>
		<p>Выберите свободный автомобиль на карте. Первые 20 минут брони бесплатно.</p>
		<a class="btn btn-primary" href="/map">Открыть карту</a>
	</section>
{:else}
	<div class="page-head">
		<div>
			<h1>{trip.brand} {trip.model}</h1>
			<p class="muted sub">{trip.plate}, {CLASS_LABEL[trip.car_class]}, тариф «{trip.tariff_name}»{trip.surge > 1 ? `, коэффициент спроса ×${trip.surge}` : ''}</p>
		</div>
		<span class="badge big {STATUS_TONE[trip.status]}">{STATUS_LABEL[trip.status]}</span>
	</div>

	{#if form?.error}<div class="alert">{form.error}</div>{/if}

	<div class="layout">
		<div class="stack col">
			<div class="stats o-stats">
				<div class="stat surface accent"><div class="label">Сейчас к оплате</div><div class="value">{money(trip.running_cost)}</div></div>
				{#if trip.status === 'reserved'}
					<div class="stat surface free-left"><div class="label">Бесплатной брони осталось</div><div class="value">{reserveLeft} мин</div></div>
				{/if}
				<div class="stat surface"><div class="label">Бронь</div><div class="value">{minutes(trip.usage.reserve_total_min)}</div></div>
				<div class="stat surface"><div class="label">В пути</div><div class="value">{minutes(trip.usage.drive_min)}</div></div>
				<div class="stat surface"><div class="label">Ожидание</div><div class="value">{minutes(trip.usage.park_min)}</div></div>
			</div>

			<div class="surface panel o-control">
				<h3>Управление</h3>
				<div class="buttons">
					{#if trip.status === 'reserved'}
						<form method="POST" action="?/start" use:enhance class="cta-bar">
							<span class="cta-info"><b>{reserveLeft} мин</b><small>бесплатно</small></span>
							<button class="btn btn-primary"><i class="bi bi-unlock"></i>Открыть и начать поездку</button>
						</form>
						<form method="POST" action="?/cancel" use:enhance><button class="btn btn-secondary">Отменить бронь</button></form>
					{:else if trip.status === 'driving'}
						<form method="POST" action="?/park" use:enhance><button class="btn btn-secondary"><i class="bi bi-p-square"></i>Ожидание (стоянка)</button></form>
					{:else if trip.status === 'parked'}
						<form method="POST" action="?/resume" use:enhance><button class="btn btn-secondary"><i class="bi bi-play"></i>Продолжить поездку</button></form>
					{/if}
				</div>
				<p class="muted small">Тариф: {perMin(trip.drive_per_min)} в пути, {perMin(trip.park_per_min)} в ожидании. Первые {trip.free_reserve_min} мин брони бесплатно.</p>
				<form method="POST" action="?/forward" use:enhance class="demo">
					<span class="muted small">Демо-режим:</span>
					{#each [5, 15, 60] as m}<button class="btn btn-secondary sm" name="minutes" value={m}>+{m} мин</button>{/each}
				</form>
			</div>

			{#if trip.status !== 'reserved'}
				<form method="POST" action="?/finish" use:enhance class="surface panel stack o-finish">
					<h3>Завершить поездку</h3>
					<p class="muted small">Нажмите на карту там, где оставляете машину, или выберите точку:</p>
					<div class="buttons">
						{#each presets[trip.city_id] ?? [] as [label, lat, lon]}
							<button type="button" class="btn btn-secondary sm" class:on={picked?.[0] === lat && picked?.[1] === lon} onclick={() => (picked = [lat, lon])}>{label}</button>
						{/each}
					</div>
					{#if check}
						<p class="zone">
							<span class="badge {check.allowed ? (check.fee ? 'warn' : 'ok') : 'bad'}">
								{check.zone ? ZONE_LABEL[check.zone.kind] : 'Вне зоны обслуживания'}
							</span>
							{check.zone?.name ?? ''}{check.fee ? `, сбор ${money(check.fee)}` : ''}
						</p>
					{/if}
					<input type="hidden" name="lat" value={target?.[0]} />
					<input type="hidden" name="lon" value={target?.[1]} />
					<div class="field">
						<label for="distance">Пробег по одометру, км</label>
						<input class="input" id="distance" name="distance" type="number" min="0" step="0.1" bind:value={distance} placeholder="примерно {autoKm}" />
					</div>
					<div class="cta-bar">
						<span class="cta-info">
							{#if check && !check.allowed}<b class="bad">Запрещено</b><small>выберите точку</small>
							{:else}<b>{money(trip.running_cost)}</b><small>{check?.fee ? `плюс сбор ${money(check.fee)}` : 'к оплате сейчас'}</small>{/if}
						</span>
						<button class="btn btn-primary" disabled={!check?.allowed}>Завершить и оплатить</button>
					</div>
				</form>
			{/if}
		</div>

		<div class="stack col">
			<div class="o-map">
				<MapView center={target ?? [trip.lat, trip.lon]} zoom={11} cars={[trip]} zones={data.zones} selectedId={trip.car_id}
					picked={picked} route={picked ? [[trip.lat, trip.lon], picked] : null} height="var(--map-h)"
					onPick={(p) => trip.status !== 'reserved' && (picked = p)} />
			</div>
			<div class="surface panel o-events">
				<h3>Журнал поездки №{trip.trip_id}</h3>
				<ol class="events">
					{#each trip.events as e}<li><b>{EVENT_LABEL[e.kind] ?? e.kind}</b> <span class="muted">{dateTime(e.at)}</span></li>{/each}
				</ol>
			</div>
		</div>
	</div>
{/if}

<style>
	.layout {
		--map-h: 460px;
		display: grid;
		grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
		gap: var(--space-4);
		align-items: start;
	}

	.sub {
		margin: 0.25rem 0 0;
	}

	.badge.big {
		font-size: 1rem;
		padding: 0.4rem 0.9rem;
	}

	.stat.accent {
		background: var(--accent-soft);
	}

	h3 {
		font-size: 1.1rem;
		margin-bottom: var(--space-3);
	}

	.buttons {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-2);
	}

	.small {
		font-size: var(--text-5);
		margin: var(--space-3) 0 0;
	}

	.demo {
		display: flex;
		align-items: center;
		gap: var(--space-2);
		margin-top: var(--space-3);
		padding-top: var(--space-3);
		border-top: var(--border-light);
	}

	.demo .small {
		margin: 0;
	}

	.btn.sm {
		padding: 0.35rem 0.75rem;
		font-size: var(--text-5);
	}

	.btn.sm.on {
		border-color: var(--text-primary);
		background: var(--bg-muted);
	}

	.zone {
		margin: 0;
	}

	.bad {
		color: #a12525;
	}

	.events {
		margin: 0;
		padding-left: 1.2rem;
		display: grid;
		gap: 0.25rem;
	}

	.empty,
	.invoice {
		max-width: 560px;
		margin: var(--space-5) auto;
	}

	.inv-head {
		text-align: center;
		padding-block: var(--space-3) var(--space-4);
	}

	.inv-head i {
		font-size: 2.6rem;
		color: var(--accent);
	}

	.inv-head h1 {
		font-size: 1.5rem;
		margin: var(--space-2) 0 var(--space-1);
	}

	.inv-head p {
		margin: 0;
		font-size: var(--text-5);
	}

	.total {
		display: flex;
		justify-content: space-between;
		align-items: baseline;
		padding: var(--space-3) 0;
		border-block: var(--border-base);
	}

	.total span {
		font-weight: 600;
	}

	.total-sum {
		font-family: var(--font-heading);
		font-size: 1.8rem;
	}

	.lines {
		margin: 0 0 var(--space-4);
	}

	.lines div {
		display: flex;
		justify-content: space-between;
		gap: var(--space-3);
		padding: 0.65rem 0;
		border-bottom: var(--border-light);
	}

	.lines dt {
		color: var(--text-secondary);
	}

	.lines dd {
		margin: 0;
		font-weight: 600;
		text-align: right;
	}

	@media (max-width: 980px) {
		.layout {
			grid-template-columns: 1fr;
		}
	}

	@media (max-width: 760px) {
		.page-head {
			flex-wrap: nowrap;
			align-items: flex-start;
		}

		.badge.big {
			font-size: 0.8rem;
			padding: 0.3rem 0.7rem;
			margin-top: 0.3rem;
		}

		.layout {
			--map-h: 260px;
			display: flex;
			flex-direction: column;
			align-items: stretch;
			gap: var(--space-3);
		}

		.col {
			display: contents;
		}

		.o-stats { order: 1; }
		.o-map { order: 2; }
		.o-finish { order: 3; }
		.o-control { order: 4; }
		.o-events { order: 5; }

		.o-stats {
			grid-template-columns: repeat(3, minmax(0, 1fr));
		}

		.o-stats .accent {
			grid-column: 1 / -1;
		}

		.o-stats .free-left {
			display: none;
		}

		.o-stats .stat:not(.accent) .value {
			font-size: 1rem;
		}

		.o-stats .accent .value {
			font-size: 1.6rem;
		}

		h3 {
			font-size: 1rem;
		}

		.demo {
			flex-wrap: wrap;
		}

		.invoice {
			margin: 0 auto;
			border: 0;
			background: none;
			padding: 0;
		}
	}
</style>
