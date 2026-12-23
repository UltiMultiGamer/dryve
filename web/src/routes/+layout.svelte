<script>
	import favicon from '$lib/assets/favicon.svg';
	import 'bootstrap-icons/font/bootstrap-icons.min.css';
	import '$lib/styles/design-system.css';
	import AppNavbar from '$lib/components/AppNavbar.svelte';
	import AppFooter from '$lib/components/AppFooter.svelte';

	let { children, data } = $props();
</script>

<svelte:head>
	<link rel="icon" href={favicon} />
	<title>Dryve — каршеринг</title>
</svelte:head>

<div class="app-shell">
	<AppNavbar user={data.user} tripStatus={data.activeTripStatus} />
	<main class="container page-shell">
		{@render children()}
	</main>
	<AppFooter />
</div>

<style>
	.app-shell {
		min-height: 100vh;
		display: flex;
		flex-direction: column;
	}

	main {
		flex: 1;
		width: min(100% - 2rem, var(--container-max));
	}
</style>
