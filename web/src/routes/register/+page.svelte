<script>
	let { form } = $props();
	const fields = [
		['fullName', 'ФИО', 'text', 'Иванов Иван Иванович'],
		['email', 'Электронная почта', 'email', 'you@example.com'],
		['phone', 'Телефон', 'tel', '+79991234567'],
		['password', 'Пароль', 'password', ''],
		['birthDate', 'Дата рождения', 'date', ''],
		['licenseNumber', 'Номер водительского удостоверения', 'text', '77 00 123456'],
		['licenseIssuedAt', 'Дата выдачи ВУ', 'date', '']
	];
</script>

<svelte:head><title>Регистрация — Dryve</title></svelte:head>

<section class="auth surface">
	<h1>Регистрация</h1>
	<p class="muted">Требования: возраст от 19 лет и стаж от 1 года (для классов «Премиум» и «Спорт» — 23 года и 3 года).</p>
	{#if form?.error}<div class="alert">{form.error}</div>{/if}
	<form method="POST" class="grid">
		{#each fields as [name, label, type, placeholder]}
			<div class="field" class:wide={name === 'fullName'}>
				<label for={name}>{label}</label>
				<input class="input" id={name} {name} {type} {placeholder} required value={form?.[name] ?? ''} />
			</div>
		{/each}
		<button class="btn btn-primary wide" type="submit">Создать аккаунт</button>
	</form>
</section>

<style>
	.auth {
		max-width: 640px;
		margin: var(--space-5) auto;
		padding: var(--space-5);
	}

	.grid {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
		gap: var(--space-3);
	}

	.wide {
		grid-column: 1 / -1;
	}
</style>
