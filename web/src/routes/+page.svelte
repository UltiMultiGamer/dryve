<script>
	import CarImage from '$lib/components/CarImage.svelte';
	import { CLASS_LABEL, perMin } from '$lib/format.js';
	let { data } = $props();

	const steps = [
		['bi-geo-alt', 'Найдите машину', 'Свободные автомобили рядом на карте, с расстоянием и уровнем топлива.'],
		['bi-bookmark-check', 'Забронируйте', 'Первые 20 минут брони бесплатно — успеете дойти.'],
		['bi-unlock', 'Откройте из приложения', 'Осмотрите машину и начните поездку без ключей и офисов.'],
		['bi-flag', 'Завершите в зоне', 'Оставьте машину в разрешённой зоне — оплата спишется автоматически.']
	];
	const order = ['economy', 'comfort', 'premium', 'sport'];
	let models = $derived(order.map((c) => data.models.find((m) => m.car_class === c)).filter(Boolean));
</script>

<svelte:head><title>Dryve — каршеринг легковых автомобилей</title></svelte:head>

<section class="hero">
	<div>
		<h1>Машина в нескольких минутах от вас. Поминутно.</h1>
		<p class="lead">Dryve — поминутная аренда легковых автомобилей в Москве, Санкт-Петербурге и Казани. Бронирование, поездка и оплата — в одном приложении.</p>
		<div class="cta">
			<a class="btn btn-primary" href="/map">Найти автомобиль</a>
			<a class="btn btn-secondary" href="/tariffs">Тарифы</a>
		</div>
	</div>
	<div class="cities">
		{#each data.cities as c}
			<a class="city surface" href="/map?city={c.city_id}">
				<span><b>{c.name}</b><small>{c.region}</small></span>
				<span class="right"><b>{c.available}</b><small>свободно, от {perMin(c.from_price)}</small></span>
			</a>
		{/each}
	</div>
</section>

<section class="section">
	<h2 class="section-title">Как это работает</h2>
	<ol class="steps">
		{#each steps as [icon, title, text], i}
			<li class="surface"><i class="bi {icon}"></i><b>{i + 1}. {title}</b><p>{text}</p></li>
		{/each}
	</ol>
</section>

<section class="section">
	<h2 class="section-title">Классы автомобилей</h2>
	<div class="models">
		{#each models as m}
			<a class="model surface" href="/map?class={m.car_class}">
				<CarImage src={m.image_url} alt="{m.brand} {m.model}" height="150px" />
				<span><b>{CLASS_LABEL[m.car_class]}</b> <small class="muted">например, {m.brand} {m.model}</small></span>
			</a>
		{/each}
	</div>
</section>

<style>
	.hero {
		display: grid;
		grid-template-columns: 1.3fr 1fr;
		gap: var(--space-5);
		align-items: center;
		padding-block: var(--space-5);
	}

	.lead {
		font-size: 1.1rem;
		max-width: 52ch;
	}

	.cta {
		display: flex;
		gap: var(--space-2);
		flex-wrap: wrap;
	}

	.cities {
		display: grid;
		gap: var(--space-3);
	}

	.city {
		display: flex;
		justify-content: space-between;
		padding: var(--space-3) var(--space-4);
		text-decoration: none;
	}

	.city small {
		display: block;
		color: var(--text-secondary);
		font-size: var(--text-5);
	}

	.right {
		text-align: right;
	}

	.section {
		padding-block: var(--space-5);
	}

	.steps {
		list-style: none;
		padding: 0;
		margin: 0;
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
		gap: var(--space-3);
	}

	.steps li {
		padding: var(--space-4);
	}

	.steps i {
		display: block;
		font-size: 1.6rem;
		color: var(--accent);
		margin-bottom: var(--space-2);
	}

	.steps p {
		margin: var(--space-2) 0 0;
		font-size: 0.95rem;
	}

	.models {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
		gap: var(--space-3);
	}

	.model {
		overflow: hidden;
		text-decoration: none;
	}

	.model span {
		display: block;
		padding: var(--space-3);
	}

	@media (max-width: 860px) {
		.hero {
			grid-template-columns: 1fr;
		}
	}
</style>
