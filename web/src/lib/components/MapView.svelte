<script>
	// Карта на Leaflet (OpenStreetMap). Показывает автомобили, зоны, позицию клиента и маршрут.
	import { onMount, onDestroy } from 'svelte';
	import 'leaflet/dist/leaflet.css';

	let {
		center = [55.7558, 37.6173],
		zoom = 12,
		cars = [],
		zones = [],
		me = null,
		route = null,
		picked = null,
		selectedId = null,
		height = '480px',
		onPick = null,
		onSelect = null
	} = $props();

	let el;
	let L;
	let map = $state.raw(null);
	let layer;
	let resizer;

	const ZONE_STYLE = {
		finish: { color: '#00a86b', weight: 2, fillOpacity: 0.05 },
		forbidden: { color: '#e03a3a', weight: 2, fillOpacity: 0.25 },
		paid: { color: '#e06c28', weight: 2, fillOpacity: 0.2 }
	};

	const CAR_SVG =
		'<svg viewBox="0 0 16 16" width="15" height="15" fill="currentColor" aria-hidden="true"><path d="M2.52 3.515A2.5 2.5 0 0 1 4.82 2h6.362c1 0 1.904.596 2.298 1.515l.792 1.848c.075.175.21.319.38.404.5.25.855.715.965 1.262l.335 1.679q.05.242.049.49v.413c0 .814-.39 1.543-1 1.997V13.5a.5.5 0 0 1-.5.5h-2a.5.5 0 0 1-.5-.5v-1.338c-1.292.048-2.745.088-4 .088s-2.708-.04-4-.088V13.5a.5.5 0 0 1-.5.5h-2a.5.5 0 0 1-.5-.5v-1.892c-.61-.454-1-1.183-1-1.997v-.413a2.5 2.5 0 0 1 .049-.49l.335-1.68c.11-.546.465-1.012.964-1.261a.8.8 0 0 0 .381-.404l.792-1.848ZM3 10a1 1 0 1 0 0-2 1 1 0 0 0 0 2m10 0a1 1 0 1 0 0-2 1 1 0 0 0 0 2M6 8a1 1 0 0 0 0 2h4a1 1 0 1 0 0-2zM2.906 5.189a.51.51 0 0 0 .497.731c.91-.073 3.35-.17 4.597-.17s3.688.097 4.597.17a.51.51 0 0 0 .497-.731l-.956-1.913A.5.5 0 0 0 11.691 3H4.309a.5.5 0 0 0-.447.276L2.906 5.19Z"/></svg>';

	function carIcon(car) {
		const selected = car.car_id === selectedId;
		const low = car.fuel_level < 25;
		return L.divIcon({
			className: '',
			iconSize: [30, 30],
			iconAnchor: [15, 15],
			html: `<div class="dv-car ${selected ? 'is-selected' : ''} ${low ? 'is-low' : ''}">${CAR_SVG}</div>`
		});
	}

	function draw() {
		if (!map) return;
		layer.clearLayers();
		for (const z of zones) {
			L.polygon(z.polygon, ZONE_STYLE[z.kind] ?? {}).bindTooltip(z.name).addTo(layer);
		}
		for (const car of cars) {
			L.marker([car.lat, car.lon], { icon: carIcon(car), title: `${car.brand} ${car.model}` })
				.on('click', () => onSelect?.(car))
				.addTo(layer);
		}
		if (me) {
			L.circleMarker(me, { radius: 8, color: '#1f4f99', fillColor: '#3b82f6', fillOpacity: 1, weight: 3 })
				.bindTooltip('Вы здесь')
				.addTo(layer);
		}
		if (picked) {
			L.circleMarker(picked, { radius: 9, color: '#0a1f16', fillColor: '#ffffff', fillOpacity: 1, weight: 3 })
				.bindTooltip('Точка завершения')
				.addTo(layer);
		}
		if (route?.length > 1) {
			L.polyline(route, { color: '#0a1f16', weight: 3, dashArray: '6 6' }).addTo(layer);
		}
	}

	onMount(async () => {
		L = (await import('leaflet')).default;
		map = L.map(el, { zoomControl: true, attributionControl: false }).setView(center, zoom);
		// без префикса библиотеки: остаётся только обязательная подпись источника карты
		L.control.attribution({ prefix: false }).addTo(map);
		L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
			maxZoom: 19,
			attribution: '&copy; участники OpenStreetMap'
		}).addTo(map);
		layer = L.layerGroup().addTo(map);
		map.on('click', (e) => onPick?.([e.latlng.lat, e.latlng.lng]));
		// контейнер может поменять размер после загрузки шрифтов и перестроения сетки
		resizer = new ResizeObserver(() => map?.invalidateSize());
		resizer.observe(el);
		draw();
	});

	$effect(() => {
		void [cars, zones, me, route, picked, selectedId];
		draw();
	});

	$effect(() => {
		if (!map) return;
		if (route?.length > 1) map.fitBounds(route, { padding: [40, 40], maxZoom: 14, animate: false });
		else map.setView(center, map.getZoom(), { animate: false });
	});

	onDestroy(() => {
		resizer?.disconnect();
		map?.remove();
		map = null;
	});
</script>

<div class="map" bind:this={el} style:height></div>

<style>
	.map {
		width: 100%;
		border-radius: var(--radius-md);
		border: var(--border-base);
		overflow: hidden;
		background: #e8eee9;
		z-index: 0;
	}

	:global(.dv-car) {
		width: 30px;
		height: 30px;
		display: grid;
		place-items: center;
		border-radius: 50%;
		background: var(--accent);
		color: #fff;
		border: 2px solid #fff;
		box-shadow: 0 1px 4px rgba(0, 0, 0, 0.35);
		font-size: 14px;
	}

	:global(.dv-car.is-low) {
		background: #e06c28;
	}

	:global(.dv-car.is-selected) {
		background: #0a1f16;
		transform: scale(1.25);
	}
</style>
