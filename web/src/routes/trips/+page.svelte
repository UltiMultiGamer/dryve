<script>
	import { CLASS_LABEL, STATUS_LABEL, STATUS_TONE, dateTime, km, minutes, money } from '$lib/format.js';
	let { data } = $props();
</script>

<svelte:head><title>Мои поездки — Dryve</title></svelte:head>

<div class="page-head"><div><h1>Мои поездки</h1></div></div>

<div class="stats">
	<div class="stat surface"><div class="label">Поездок</div><div class="value">{data.totals.count}</div></div>
	<div class="stat surface"><div class="label">Потрачено</div><div class="value">{money(data.totals.spent)}</div></div>
	<div class="stat surface"><div class="label">Проехано</div><div class="value">{km(data.totals.km)}</div></div>
	<div class="stat surface"><div class="label">В аренде</div><div class="value">{minutes(data.totals.minutes)}</div></div>
</div>

<div class="surface table-wrap history">
	<table class="table">
		<thead>
			<tr><th>№</th><th>Дата</th><th>Автомобиль</th><th>Тариф</th><th>Статус</th><th class="num">В пути</th><th class="num">Ожидание</th><th class="num">Пробег</th><th class="num">Стоимость</th></tr>
		</thead>
		<tbody>
			{#each data.trips as t}
				<tr>
					<td>{t.trip_id}</td>
					<td>{dateTime(t.reserved_at)}</td>
					<td>{t.brand} {t.model}<br /><small class="muted">{CLASS_LABEL[t.car_class]}, {t.plate}</small></td>
					<td>{t.tariff_name}</td>
					<td><span class="badge {STATUS_TONE[t.status]}">{STATUS_LABEL[t.status]}</span></td>
					<td class="num">{minutes(t.drive_min)}</td>
					<td class="num">{minutes(t.park_min)}</td>
					<td class="num">{km(t.distance_km)}</td>
					<td class="num">{t.cost === null ? '—' : money(t.cost)}</td>
				</tr>
			{:else}
				<tr><td colspan="9" class="muted">Поездок пока нет. <a href="/map">Найти автомобиль</a></td></tr>
			{/each}
		</tbody>
	</table>
</div>

<style>
	.history {
		margin-top: var(--space-4);
	}
</style>
