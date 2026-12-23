<script>
	import { CLASS_LABEL, ZONE_LABEL, money, perMin } from '$lib/format.js';
	let { data } = $props();
	let byClass = $derived(Object.keys(CLASS_LABEL).map((c) => [c, data.tariffs.filter((t) => t.car_class === c)]));
</script>

<svelte:head><title>Тарифы — Dryve</title></svelte:head>

<div class="page-head">
	<div><h1>Тарифы</h1></div>
	<nav class="cities">
		{#each data.cities as c}<a class="btn {c.city_id === data.cityId ? 'btn-primary' : 'btn-secondary'}" href="?city={c.city_id}">{c.name}</a>{/each}
	</nav>
</div>

<p>Первые 20 минут бронирования бесплатно, далее — по цене минуты ожидания. Пакеты выгодны для длинных поездок:
	время сверх пакета оплачивается по минутной цене, пробег сверх включённого — по цене километра. Сервис сам подсказывает самый выгодный тариф.</p>

<div class="grid">
	{#each byClass as [cls, list]}
		<section class="surface panel">
			<h2>{CLASS_LABEL[cls]}</h2>
			<table class="table">
				<tbody>
					{#each list as t}
						<tr>
							<td><b>{t.name}</b></td>
							<td class="num">
								{#if t.kind === 'minute'}{perMin(t.drive_per_min)}<br /><small class="muted">ожидание {perMin(t.park_per_min)}</small>
								{:else}{money(t.package_price)}<br /><small class="muted">{t.km_included} км, далее {money(t.overrun_per_km)}/км</small>{/if}
							</td>
						</tr>
					{/each}
				</tbody>
			</table>
		</section>
	{/each}
</div>

<h2 class="zones-title">Зоны завершения</h2>
<div class="surface table-wrap">
	<table class="table">
		<thead><tr><th>Зона</th><th>Правило</th><th class="num">Сбор</th></tr></thead>
		<tbody>
			{#each data.zones as z}
				<tr><td>{z.name}</td><td><span class="badge {z.kind === 'finish' ? 'ok' : z.kind === 'paid' ? 'warn' : 'bad'}">{ZONE_LABEL[z.kind]}</span></td><td class="num">{z.finish_fee > 0 ? money(z.finish_fee) : '—'}</td></tr>
			{/each}
		</tbody>
	</table>
</div>

<style>
	.cities {
		display: flex;
		gap: var(--space-2);
		flex-wrap: wrap;
	}

	.grid {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
		gap: var(--space-3);
	}

	h2 {
		font-size: 1.2rem;
		margin-bottom: var(--space-2);
	}

	.zones-title {
		margin-top: var(--space-5);
	}
</style>
