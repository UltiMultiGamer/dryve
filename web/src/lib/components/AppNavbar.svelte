<script>
	import { page } from '$app/state';
	import AppBrand from '$lib/components/AppBrand.svelte';
	import { STATUS_LABEL } from '$lib/format.js';

	let { user = null, tripStatus = null } = $props();
	let open = $state(false);

	const items = [
		{ href: '/map', label: 'Карта', icon: 'bi-geo-alt' },
		{ href: '/tariffs', label: 'Тарифы', icon: 'bi-tags' },
		{ href: '/trips', label: 'Поездки', icon: 'bi-clock-history' },
		{ href: '/fleet', label: 'Автопарк', icon: 'bi-speedometer2' }
	];

	const isActive = (href) => page.url.pathname === href || page.url.pathname.startsWith(`${href}/`);
</script>

<header class="app-header">
	<div class="container bar">
		<AppBrand href="/" />
		<div class="mobile-right">
			{#if tripStatus && page.url.pathname !== '/trip'}
				<a href="/trip" class="trip-pill compact"><span class="dot"></span>{STATUS_LABEL[tripStatus]}</a>
			{/if}
			<button class="menu-btn" aria-label="Меню" aria-expanded={open} onclick={() => (open = !open)}>
				<i class="bi {open ? 'bi-x-lg' : 'bi-list'}"></i>
			</button>
		</div>
		<nav class:open aria-label="Основная навигация">
			{#each items as item}
				<a href={item.href} class:active={isActive(item.href)} onclick={() => (open = false)}>
					<i class="bi {item.icon}"></i>{item.label}
				</a>
			{/each}
			{#if tripStatus}
				<a href="/trip" class="trip-pill" onclick={() => (open = false)}>
					<span class="dot"></span>{STATUS_LABEL[tripStatus]}
				</a>
			{/if}
			{#if user}
				<a href="/profile" class:active={isActive('/profile')} onclick={() => (open = false)}>
					<i class="bi bi-person-circle"></i>{user.name.split(' ')[0]}
				</a>
				<form method="POST" action="/logout" class="inline-form">
					<button class="link-btn" type="submit"><i class="bi bi-box-arrow-right"></i>Выйти</button>
				</form>
			{:else}
				<a class="btn btn-primary login" href="/login">Войти</a>
			{/if}
		</nav>
	</div>
</header>

<style>
	.app-header {
		position: sticky;
		top: 0;
		z-index: 1000;
		border-bottom: var(--border-light);
		background: rgba(255, 255, 255, 0.88);
		backdrop-filter: blur(14px);
	}

	.bar {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: var(--space-4);
		min-height: 64px;
		width: min(100% - 2rem, var(--container-max));
	}

	nav {
		display: flex;
		align-items: center;
		gap: var(--space-1);
	}

	nav a,
	.link-btn {
		display: inline-flex;
		align-items: center;
		gap: 0.4rem;
		padding: 0.5rem 0.75rem;
		border-radius: var(--radius-sm);
		text-decoration: none;
		font-weight: 600;
		color: var(--text-secondary);
		background: none;
		border: 0;
		cursor: pointer;
	}

	nav a:hover,
	.link-btn:hover,
	nav a.active {
		color: var(--text-primary);
		background: var(--bg-muted);
	}

	nav a.login {
		color: #fff;
		margin-left: var(--space-2);
	}

	.trip-pill {
		color: var(--accent-strong) !important;
		background: var(--accent-soft) !important;
	}

	.dot {
		width: 8px;
		height: 8px;
		border-radius: 50%;
		background: var(--accent);
		animation: pulse 1.4s infinite;
	}

	@keyframes pulse {
		50% {
			opacity: 0.3;
		}
	}

	.mobile-right {
		display: none;
		align-items: center;
		gap: var(--space-2);
	}

	.trip-pill.compact {
		display: inline-flex;
		align-items: center;
		gap: 0.4rem;
		padding: 0.35rem 0.7rem;
		border-radius: 999px;
		font-size: 0.85rem;
		font-weight: 600;
		text-decoration: none;
	}

	.menu-btn {
		display: none;
		border: var(--border-base);
		background: var(--bg-surface);
		border-radius: var(--radius-sm);
		padding: 0.35rem 0.6rem;
		font-size: 1.25rem;
	}

	@media (max-width: 860px) {
		.mobile-right {
			display: flex;
		}

		.menu-btn {
			display: inline-flex;
			align-items: center;
			justify-content: center;
			width: 2.5rem;
			height: 2.5rem;
			padding: 0;
			border: 0;
			background: none;
			font-size: 1.5rem;
			color: var(--text-primary);
		}

		.bar {
			min-height: 56px;
		}

		nav .trip-pill {
			display: none;
		}

		nav {
			display: none;
			position: absolute;
			top: 56px;
			left: 0;
			right: 0;
			flex-direction: column;
			align-items: stretch;
			padding: var(--space-3) var(--space-4);
			background: #fff;
			border-bottom: var(--border-light);
		}

		nav.open {
			display: flex;
		}
	}
</style>
