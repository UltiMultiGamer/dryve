<script>
	import CarImage from '$lib/components/CarImage.svelte';
	import { CAR_STATUS_LABEL, CLASS_LABEL, money, perMin } from '$lib/format.js';

	let { data, form } = $props();
	let car = $derived(data.car);
	let tariffId = $state(null);
	let chosen = $derived(tariffId ?? data.bestTariffId);
	let chosenQuote = $derived(data.quotes.find((q) => q.tariff_id === chosen));
</script>

<svelte:head><title>{car.brand} {car.model} — Dryve</title></svelte:head>

<a class="back muted" href="/map?city={car.city_id}"><i class="bi bi-arrow-left"></i> К карте</a>

<div class="layout">
	<section class="surface card">
		<CarImage src={car.image_url} alt="{car.brand} {car.model}" height="300px" eager />
		<div class="body">
			<div class="row">
				<h1>{car.brand} {car.model}</h1>
				<span class="badge {car.status === 'available' ? 'ok' : 'warn'}">{CAR_STATUS_LABEL[car.status]}</span>
			</div>
			<dl class="specs">
				{#each [['Класс', CLASS_LABEL[car.car_class]], ['Госномер', car.plate], ['Год', car.year], ['Кузов', car.body_type],
					['Двигатель', car.engine], ['Мест', car.seats], ['Цвет', car.color], ['Топливо', `${car.fuel_level}%`],
					['Пробег', `${car.mileage_km.toLocaleString('ru-RU')} км`]] as [k, v]}
					<div><dt>{k}</dt><dd>{v}</dd></div>
				{/each}
			</dl>
		</div>
	</section>

	<section class="surface card body">
		<h2>Тарифы и расчёт</h2>
		<form method="GET" class="calc">
			<div class="field"><label for="min">Минут в пути</label><input class="input" id="min" name="min" type="number" min="1" value={data.usage.drive_min} /></div>
			<div class="field"><label for="wait">Минут ожидания</label><input class="input" id="wait" name="wait" type="number" min="0" value={data.usage.park_min} /></div>
			<div class="field"><label for="km">Километров</label><input class="input" id="km" name="km" type="number" min="0" value={data.usage.distance_km} /></div>
			<button class="btn btn-secondary">Рассчитать</button>
		</form>

		{#if form?.error}<div class="alert">{form.error}</div>{/if}

		<form method="POST" action="?/reserve">
			<div class="tariffs">
				{#each data.quotes as t (t.tariff_id)}
					<label class="tariff surface" class:active={chosen === t.tariff_id}>
						<input type="radio" name="tariffId" value={t.tariff_id} checked={chosen === t.tariff_id} onchange={() => (tariffId = t.tariff_id)} />
						<span class="t-name">{t.name}
							<small class="muted">
								{#if t.kind === 'minute'}{perMin(t.drive_per_min)}, ожидание {perMin(t.park_per_min)}
								{:else}{money(t.package_price)} за {t.package_minutes / 60} ч, {t.km_included} км включено{/if}
							</small>
						</span>
						<span class="t-cost">{money(t.cost)}{#if t.tariff_id === data.bestTariffId}<span class="badge ok">выгоднее</span>{/if}</span>
					</label>
				{/each}
			</div>
			<p class="muted free">Первые 20 минут брони бесплатно.</p>
			<div class="cta-bar">
				<span class="cta-info"><b>{chosenQuote ? money(chosenQuote.cost) : ''}</b><small>тариф «{chosenQuote?.name ?? ''}»</small></span>
				<button class="btn btn-primary full" disabled={car.status !== 'available'}>Забронировать</button>
			</div>
		</form>
		<p class="muted note">Расчёт выполняет алгоритм подбора оптимального тарифа (полный перебор тарифов класса, O(T)).</p>
	</section>
</div>

<style>
	.back {
		display: inline-block;
		margin-bottom: var(--space-3);
		text-decoration: none;
	}

	.layout {
		display: grid;
		grid-template-columns: minmax(0, 1.1fr) minmax(0, 1fr);
		gap: var(--space-4);
		align-items: start;
	}

	.card {
		overflow: hidden;
	}

	.body {
		padding: var(--space-4);
	}

	.row {
		display: flex;
		justify-content: space-between;
		align-items: center;
		gap: var(--space-2);
	}

	h1 {
		font-size: 1.8rem;
		margin: 0;
	}

	h2 {
		font-size: 1.3rem;
	}

	.specs {
		display: grid;
		grid-template-columns: repeat(3, minmax(0, 1fr));
		gap: var(--space-3);
		margin: var(--space-4) 0 0;
	}

	dt {
		font-size: var(--text-5);
		color: var(--text-secondary);
	}

	dd {
		margin: 0;
		font-weight: 600;
	}

	.calc {
		display: grid;
		grid-template-columns: repeat(3, minmax(0, 1fr)) auto;
		gap: var(--space-2);
		align-items: end;
		margin-bottom: var(--space-4);
	}

	.tariffs {
		display: grid;
		gap: var(--space-2);
		margin-bottom: var(--space-3);
	}

	.tariff {
		display: grid;
		grid-template-columns: auto 1fr auto;
		gap: var(--space-3);
		align-items: center;
		padding: var(--space-3);
		cursor: pointer;
	}

	.tariff.active {
		border-color: var(--accent);
		background: var(--accent-soft);
	}

	.t-name {
		font-weight: 600;
	}

	.t-name small {
		display: block;
		font-weight: 400;
	}

	.t-cost {
		font-weight: 700;
		display: grid;
		justify-items: end;
		gap: 0.2rem;
	}

	.full {
		width: 100%;
	}

	.note {
		font-size: var(--text-5);
		margin: var(--space-3) 0 0;
	}

	.free {
		font-size: var(--text-5);
		margin: var(--space-3) 0 var(--space-2);
	}

	@media (max-width: 980px) {
		.layout,
		.calc {
			grid-template-columns: 1fr;
		}
	}

	@media (max-width: 760px) {
		.free {
			display: none;
		}

		.cta-bar .full {
			width: auto;
		}

		.calc {
			grid-template-columns: 1fr 1fr 1fr;
			align-items: end;
		}

		.calc .btn {
			grid-column: 1 / -1;
		}
	}
</style>
