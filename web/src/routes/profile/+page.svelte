<script>
	import { enhance } from '$app/forms';
	import { CLASS_LABEL, dateTime, money } from '$lib/format.js';

	let { data, form } = $props();
	let c = $derived(data.customer);
	const VERIFICATION = { verified: ['ok', 'Документы подтверждены'], pending: ['warn', 'На проверке'],
		rejected: ['bad', 'Не соответствует требованиям'], blocked: ['bad', 'Заблокирован'] };
	const FINE_KIND = { traffic: 'Нарушение ПДД (камера)', parking: 'Парковка', damage: 'Повреждение', smoking: 'Курение', other: 'Прочее' };
	const date = (d) => (d ? new Date(d).toLocaleDateString('ru-RU') : '—');
</script>

<svelte:head><title>Профиль — Dryve</title></svelte:head>

{#if data.welcome}<div class="alert success">Аккаунт создан. Проверка документов выполнена автоматически (демо).</div>{/if}
{#if form?.error}<div class="alert">{form.error}</div>{/if}

<div class="page-head">
	<div><h1>{c.full_name}</h1><p class="muted">Профиль водителя</p></div>
	<span class="badge {VERIFICATION[c.verification][0]}">{VERIFICATION[c.verification][1]}</span>
</div>

<div class="layout">
	<section class="surface panel">
		<h2>Данные</h2>
		<dl>
			<dt>Почта</dt><dd>{c.email}</dd>
			<dt>Телефон</dt><dd>{c.phone}</dd>
			<dt>Дата рождения</dt><dd>{date(c.birth_date)}</dd>
			<dt>Водительское удостоверение</dt><dd>{c.license_number ?? '—'} от {date(c.license_issued_at)}</dd>
			<dt>Рейтинг водителя</dt><dd>★ {Number(c.rating).toFixed(2)}</dd>
			<dt>С нами с</dt><dd>{date(c.created_at)}</dd>
		</dl>
	</section>

	<section class="surface panel">
		<h2>Доступ к классам</h2>
		<ul class="access">
			{#each data.access as [cls, res]}
				<li>
					<b>{CLASS_LABEL[cls]}</b>
					{#if res.ok}<span class="badge ok">доступен</span>{:else}<span class="badge bad">{res.reasons.join(', ')}</span>{/if}
				</li>
			{/each}
		</ul>
		<h2 class="fines-title">Штрафы</h2>
		{#if data.fines.length}
			<table class="table">
				<tbody>
					{#each data.fines as f}
						<tr>
							<td>{FINE_KIND[f.kind]}<br /><small class="muted">поездка №{f.trip_id}, {dateTime(f.issued_at)}</small></td>
							<td class="num">{money(f.amount)}</td>
							<td class="num">
								{#if f.status === 'issued'}
									<form method="POST" action="?/payFine" use:enhance><input type="hidden" name="fineId" value={f.fine_id} /><button class="btn btn-primary sm">Оплатить</button></form>
								{:else}<span class="badge ok">оплачен</span>{/if}
							</td>
						</tr>
					{/each}
				</tbody>
			</table>
		{:else}<p class="muted">Штрафов нет.</p>{/if}
	</section>
</div>

<style>
	.layout {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
		gap: var(--space-4);
	}

	h2 {
		font-size: 1.2rem;
	}

	dl {
		display: grid;
		grid-template-columns: max-content 1fr;
		gap: var(--space-2) var(--space-4);
		margin: 0;
	}

	dt {
		color: var(--text-secondary);
	}

	dd {
		margin: 0;
		font-weight: 600;
	}

	.access {
		list-style: none;
		padding: 0;
		margin: 0;
		display: grid;
		gap: var(--space-2);
	}

	.access li {
		display: flex;
		justify-content: space-between;
		gap: var(--space-2);
	}

	.fines-title {
		margin-top: var(--space-5);
	}

	.btn.sm {
		padding: 0.3rem 0.7rem;
		font-size: var(--text-5);
	}
</style>
