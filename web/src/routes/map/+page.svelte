<script>
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import MapView from '$lib/components/MapView.svelte';
	import CarImage from '$lib/components/CarImage.svelte';
	import { CLASS_LABEL, km, perMin } from '$lib/format.js';
	import { walkingMinutes } from '$lib/core/search.js';

	let { data, form } = $props();
	let selectedId = $state(null);
	let showAll = $state(false);
	let visibleCars = $derived(showAll ? data.cars : data.cars.slice(0, 8));
	let selected = $derived(data.cars.find((c) => c.car_id === selectedId) ?? data.cars[0] ?? null);

	function setParams(changes) {
		const params = new URLSearchParams(page.url.searchParams);
		for (const [key, value] of Object.entries(changes)) {
			if (value === null || value === '' || value === undefined) params.delete(key);
			else params.set(key, String(value));
		}
		goto(`?${params}`, { keepFocus: true, noScroll: true, replaceState: true });
	}

	function carsWord(n) {
		const m10 = n % 10, m100 = n % 100;
		if (m10 === 1 && m100 !== 11) return 'автомобиль';
		if (m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14)) return 'автомобиля';
		return 'автомобилей';
	}

	function locate() {
		navigator.geolocation?.getCurrentPosition(
			(pos) => setParams({ lat: pos.coords.latitude.toFixed(6), lon: pos.coords.longitude.toFixed(6) }),
			() => alert('Не удалось определить местоположение — используется центр города')
		);
	}
</script>

<svelte:head><title>Карта автомобилей — Dryve</title></svelte:head>

<div class="page-head">
	<div>
		<h1>Свободные автомобили</h1>
		<p class="muted sub">{data.city.name}: {data.cars.length} {carsWord(data.cars.length)} в радиусе {data.filters.radiusKm} км</p>
	</div>
	<div class="controls">
		<select class="input" aria-label="Город" value={data.city.city_id}
			onchange={(e) => setParams({ city: e.currentTarget.value, lat: null, lon: null })}>
			{#each data.cities as c}<option value={c.city_id}>{c.name}</option>{/each}
		</select>
		<select class="input" aria-label="Класс" value={data.filters.carClass ?? ''}
			onchange={(e) => setParams({ class: e.currentTarget.value })}>
			<option value="">Все классы</option>
			{#each Object.entries(CLASS_LABEL) as [code, label]}<option value={code}>{label}</option>{/each}
		</select>
		<select class="input" aria-label="Топливо" value={String(data.filters.minFuel)}
			onchange={(e) => setParams({ fuel: e.currentTarget.value })}>
			<option value="0">Любой бак</option>
			<option value="25">Бак от 25%</option>
			<option value="50">Бак от 50%</option>
		</select>
		<button class="btn btn-secondary locate" onclick={locate} aria-label="Где я"><i class="bi bi-crosshair"></i><span>Где я</span></button>
	</div>
</div>

{#if form?.error}<div class="alert">{form.error}</div>{/if}

<div class="layout">
	<div class="map-col">
		<MapView center={data.me} cars={data.cars} zones={data.zones} me={data.me} selectedId={selected?.car_id}
			height="var(--map-h)" onSelect={(car) => (selectedId = car.car_id)}
			onPick={([lat, lon]) => setParams({ lat: lat.toFixed(6), lon: lon.toFixed(6) })} />
		<ul class="legend">
			<li><span class="sw ok"></span>Зона завершения</li>
			<li><span class="sw warn"></span>Платное завершение</li>
			<li><span class="sw bad"></span>Завершение запрещено</li>
		</ul>
		<p class="muted hint">Нажмите на карту, чтобы указать своё местоположение.</p>
	</div>

	<aside class="list">
		{#if selected}
			<article class="selected surface">
				<div class="sel-img"><CarImage src={selected.image_url} alt={selected.model} height="150px" /></div>
				<div class="sel-body">
					<div class="row">
						<h3>{selected.brand} {selected.model}</h3>
						<span class="badge">{CLASS_LABEL[selected.car_class]}</span>
					</div>
					<p class="muted plate">{selected.plate}, {selected.color}, {selected.year}</p>
					<dl class="facts">
						<div><dt>Пешком</dt><dd>{km(selected.distance_km)}, ~{walkingMinutes(selected.distance_km)} мин</dd></div>
						<div><dt>Топливо</dt><dd><span class="fuel"><span class="fuel-bar" class:low={selected.fuel_level < 25}><span style:width="{selected.fuel_level}%"></span></span>{selected.fuel_level}%</span></dd></div>
						<div><dt>В пути</dt><dd>{perMin(selected.drive_per_min)}</dd></div>
						<div><dt>Ожидание</dt><dd>{perMin(selected.park_per_min)}</dd></div>
					</dl>
					<p class="muted free">Первые 20 минут брони бесплатно</p>
					<div class="actions">
						<form method="POST" action="?/reserve" class="cta-bar">
							<input type="hidden" name="carId" value={selected.car_id} />
							<span class="cta-info"><b>{selected.brand} {selected.model}</b><small>{perMin(selected.drive_per_min)} в пути</small></span>
							<button class="btn btn-primary" type="submit">Забронировать</button>
						</form>
						<a class="btn btn-secondary" href="/cars/{selected.car_id}">Подробнее</a>
					</div>
				</div>
			</article>
		{/if}
		<h2 class="list-title">Рядом с вами</h2>
		<ul class="cars">
			{#each visibleCars as car (car.car_id)}
				<li>
					<button class="car surface" class:active={car.car_id === selected?.car_id} onclick={() => (selectedId = car.car_id)}>
						<span class="name">{car.brand} {car.model}<small>{CLASS_LABEL[car.car_class]}, {car.plate}</small></span>
						<span class="dist">{km(car.distance_km)}<small>топливо {car.fuel_level}%</small></span>
					</button>
				</li>
			{:else}
				<li class="muted">Нет свободных машин по заданным условиям. Попробуйте сменить фильтры.</li>
			{/each}
		</ul>
		{#if !showAll && data.cars.length > visibleCars.length}
			<button class="btn btn-secondary more" onclick={() => (showAll = true)}>Показать все ({data.cars.length})</button>
		{/if}
	</aside>
</div>

<style>
	.sub {
		margin: 0.35rem 0 0;
	}

	.controls {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-2);
	}

	.controls .input {
		width: auto;
		min-height: 2.6rem;
		padding-block: 0.5rem;
	}

	.layout {
		--map-h: 560px;
		display: grid;
		grid-template-columns: minmax(0, 1fr) 380px;
		gap: var(--space-4);
		align-items: start;
	}

	.legend {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-1) var(--space-4);
		list-style: none;
		margin: var(--space-2) 0 0;
		padding: 0;
		font-size: var(--text-5);
		color: var(--text-secondary);
	}

	.legend li {
		display: inline-flex;
		align-items: center;
		gap: 0.4rem;
	}

	.hint {
		font-size: var(--text-5);
		margin: var(--space-1) 0 0;
	}

	.sw {
		display: inline-block;
		width: 10px;
		height: 10px;
		border-radius: 3px;
	}

	.sw.ok { background: #00a86b; }
	.sw.bad { background: #e03a3a; }
	.sw.warn { background: #e06c28; }

	.selected {
		overflow: hidden;
		margin-bottom: var(--space-4);
	}

	.sel-body {
		padding: var(--space-3) var(--space-4) var(--space-4);
	}

	.row {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: var(--space-2);
	}

	h3 {
		margin: 0;
		font-size: 1.15rem;
	}

	.plate {
		margin: 0.2rem 0 var(--space-3);
		font-size: var(--text-5);
	}

	.facts {
		display: grid;
		grid-template-columns: 1fr 1fr;
		gap: var(--space-2) var(--space-3);
		margin: 0 0 var(--space-3);
	}

	.facts dt {
		font-size: 0.78rem;
		color: var(--text-secondary);
	}

	.facts dd {
		margin: 0;
		font-weight: 600;
		font-size: 0.95rem;
	}

	.free {
		font-size: var(--text-5);
		margin: 0 0 var(--space-3);
	}

	.actions {
		display: flex;
		gap: var(--space-2);
	}

	.list-title {
		font-size: 1rem;
		margin: 0 0 var(--space-2);
	}

	.cars {
		list-style: none;
		margin: 0;
		padding: 0;
		display: grid;
		gap: var(--space-2);
		max-height: 420px;
		overflow-y: auto;
	}

	.car {
		width: 100%;
		display: flex;
		justify-content: space-between;
		align-items: center;
		gap: var(--space-2);
		padding: var(--space-2) var(--space-3);
		cursor: pointer;
		text-align: left;
		font: inherit;
		color: inherit;
	}

	.car.active {
		border-color: var(--accent);
		background: var(--accent-soft);
	}

	.car small {
		display: block;
		color: var(--text-secondary);
		font-size: 0.8rem;
		font-weight: 400;
	}

	.name {
		font-weight: 600;
	}

	.more {
		width: 100%;
		margin-top: var(--space-2);
	}

	.dist {
		text-align: right;
		font-weight: 600;
		white-space: nowrap;
	}

	@media (max-width: 980px) {
		.layout {
			grid-template-columns: 1fr;
		}
	}

	@media (max-width: 760px) {
		.page-head {
			display: block;
		}

		.controls {
			flex-wrap: nowrap;
			overflow-x: auto;
			margin: var(--space-3) calc(-1 * var(--space-4)) 0;
			padding: 0 var(--space-4) 2px;
			scrollbar-width: none;
		}

		.controls .input {
			flex: none;
			min-height: 2.4rem;
			padding: 0.4rem 2rem 0.4rem 0.8rem;
			font-size: 0.9rem;
			border-radius: 999px;
		}

		.locate {
			flex: none;
			width: 2.4rem;
			height: 2.4rem;
			padding: 0;
			border-radius: 50%;
		}

		.locate span {
			display: none;
		}

		.layout {
			--map-h: 44vh;
			gap: var(--space-3);
		}

		.hint {
			display: none;
		}

		.selected {
			display: grid;
			grid-template-columns: 112px minmax(0, 1fr);
			margin-bottom: var(--space-4);
		}

		.sel-img {
			display: flex;
			align-items: center;
			padding-left: var(--space-2);
		}

		.sel-img :global(.car-image-frame) {
			height: 96px;
			background: #fff;
		}

		.sel-img :global(.photo) {
			object-fit: contain;
		}

		.sel-body {
			padding: var(--space-3);
		}

		h3 {
			font-size: 1rem;
		}

		.row .badge {
			display: none;
		}

		.plate {
			margin-bottom: var(--space-2);
		}

		.facts {
			gap: var(--space-1) var(--space-2);
			margin-bottom: 0;
		}

		.facts dd {
			font-size: 0.85rem;
		}

		.free {
			display: none;
		}

		.actions {
			margin-top: var(--space-2);
		}

		.actions .btn-secondary {
			padding: 0;
			border: 0;
			background: none;
			color: var(--accent-strong);
			font-size: var(--text-5);
		}

		.cars {
			max-height: none;
			overflow: visible;
		}
	}
</style>
