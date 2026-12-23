<script>
	let { data, form } = $props();
</script>

<svelte:head><title>Вход — Dryve</title></svelte:head>

<section class="auth surface">
	<h1>Вход</h1>
	{#if form?.error}<div class="alert">{form.error}</div>{/if}
	<form method="POST" class="stack">
		<input type="hidden" name="next" value={data.next} />
		<div class="field">
			<label for="email">Электронная почта</label>
			<input class="input" id="email" name="email" type="email" required value={form?.email ?? 'demo@dryve.app'} />
		</div>
		<div class="field">
			<label for="password">Пароль</label>
			<input class="input" id="password" name="password" type="password" required value="123456" />
		</div>
		<button class="btn btn-primary" type="submit">Войти</button>
	</form>
	<p class="muted hint">Демо-аккаунт: <b>demo@dryve.app</b> / <b>123456</b>. Нет аккаунта? <a href="/register">Регистрация</a></p>
</section>

<style>
	.auth {
		max-width: 440px;
		margin: var(--space-5) auto;
		padding: var(--space-5);
	}

	.hint {
		margin: var(--space-4) 0 0;
		font-size: var(--text-5);
	}
</style>
