<script>
	import MapView from '$lib/components/MapView.svelte';
	import { CAR_STATUS_LABEL, CLASS_LABEL, km, money } from '$lib/format.js';

	let { data } = $props();
	let maxDaily = $derived(Math.max(1, ...data.daily.map((d) => d.revenue)));
	let totalRevenue = $derived(data.revenue.reduce((s, r) => s + r.revenue, 0));
	let totalTrips = $derived(data.revenue.reduce((s, r) => s + r.trips, 0));
	let route = $derived([data.refuel.depot, ...data.refuel.stops.map((s) => [s.lat, s.lon])]);
</script>

<svelte:head><title>Автопарк — Dryve</title></svelte:head>

<div class="page-head">
	<div><h1>Автопарк</h1><p class="muted">{data.city.name}, панель оператора (демо)</p></div>
	<nav class="cities">
		{#each data.cities as c}<a class="btn {c.city_id === data.cityId ? 'btn-primary' : 'btn-secondary'}" href="?city={c.city_id}">{c.name}</a>{/each}
	</nav>
</div>

<div class="stats">
	<div class="stat surface"><div class="label">Автомобилей</div><div class="value">{data.carsTotal}</div></div>
	<div class="stat surface"><div class="label">Выручка за 30 дней</div><div class="value">{money(totalRevenue)}</div></div>
	<div class="stat surface"><div class="label">Поездок за 30 дней</div><div class="value">{totalTrips}</div></div>
	<div class="stat surface"><div class="label">Загрузка парка</div><div class="value">{(data.utilization * 100).toFixed(1)}%</div></div>
</div>

<div class="grid">
	<section class="surface panel">
		<h2>Выручка по дням</h2>
		<div class="bars" role="img" aria-label="Выручка по дням за 30 дней">
			{#each data.daily as d}
				<div class="bar" style:height="{(d.revenue / maxDaily) * 100}%" title="{new Date(d.day).toLocaleDateString('ru-RU')}: {money(d.revenue)}, поездок {d.trips}"></div>
			{/each}
		</div>
		<h2 class="mt">По классам</h2>
		<table class="table">
			<thead><tr><th>Класс</th><th class="num">Поездок</th><th class="num">Выручка</th><th class="num">Средний чек</th></tr></thead>
			<tbody>
				{#each data.revenue as r}
					<tr><td>{CLASS_LABEL[r.car_class]}</td><td class="num">{r.trips}</td><td class="num">{money(r.revenue)}</td><td class="num">{money(r.avg_check)}</td></tr>
				{/each}
			</tbody>
		</table>
		<h2 class="mt">Состояние</h2>
		<div class="status-row">
			{#each data.byStatus as s}<span class="badge">{CAR_STATUS_LABEL[s.status]}: {s.n}</span>{/each}
		</div>
	</section>

	<section class="surface panel">
		<h2>Маршрут заправщика</h2>
		<p class="muted small">Машины с топливом ниже 25%, порядок объезда — «ближайший сосед» + улучшение 2-opt. Длина маршрута: <b>{km(data.refuel.lengthKm)}</b>.</p>
		<MapView center={data.refuel.depot} zoom={11} cars={data.refuel.stops} zones={data.zones} me={data.refuel.depot} route={route} height="360px" />
		<ol class="stops">
			{#each data.refuel.stops as s}
				<li>{s.brand} {s.model} <span class="muted">{s.plate}</span> — <span class="badge {s.priority <= 2 ? 'bad' : 'warn'}">{s.fuel_level}%</span></li>
			{:else}<li class="muted">Заправка не требуется</li>{/each}
		</ol>
	</section>
</div>

<style>
	.cities {
		display: flex;
		gap: var(--space-2);
		flex-wrap: wrap;
	}

	.grid {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(360px, 1fr));
		gap: var(--space-4);
		margin-top: var(--space-4);
	}

	h2 {
		font-size: 1.15rem;
	}

	.mt {
		margin-top: var(--space-4);
	}

	.bars {
		display: flex;
		align-items: flex-end;
		gap: 3px;
		height: 160px;
		padding-bottom: 2px;
		border-bottom: var(--border-base);
	}

	.bar {
		flex: 1;
		min-height: 2px;
		background: var(--accent);
		border-radius: 3px 3px 0 0;
	}

	.status-row {
		display: flex;
		gap: var(--space-2);
		flex-wrap: wrap;
	}

	.small {
		font-size: var(--text-5);
	}

	.stops {
		margin: var(--space-3) 0 0;
		padding-left: 1.3rem;
		display: grid;
		gap: 0.3rem;
	}
</style>
