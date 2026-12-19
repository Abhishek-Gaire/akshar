<!--
  Copyright (C) 2026 The Akshar Contributors
  Licensed under the Apache License, Version 2.0
-->
<script lang="ts">
	import { pickText } from '$lib/i18n';
	import { DEVANAGARI_HELPER_GROUPS } from '$lib/labTaxonomy';
	import { usePreferences } from '$lib/preferences.svelte';

	interface Props {
		onInsert: (char: string) => void;
		defaultOpen?: boolean;
		targetLabel?: string;
	}

	let { onInsert, defaultOpen = false, targetLabel = '' }: Props = $props();
	const prefs = usePreferences();

	let open = $state(false);
	let initialized = $state(false);

	$effect(() => {
		if (!initialized) {
			open = defaultOpen;
			initialized = true;
		}
	});
</script>

<div class="helper-wrap">
	<div class="helper-header">
		<button
			type="button"
			class="helper-toggle"
			aria-expanded={open}
			onclick={() => (open = !open)}
		>
			<span class="deva helper-icon" aria-hidden="true">अ</span>
			<span>
				{pickText(
					prefs.locale,
					'Quick Devanagari Helper (No Nepali keyboard needed)',
					'द्रुत देवनागरी सहयोगी (नेपाली किबोर्ड बिना नै टाइप गर्नुहोस्)'
				)}
			</span>
			<span class="helper-caret">{open ? '▲' : '▼'}</span>
		</button>
		{#if targetLabel}
			<span class="form-hint">{targetLabel}</span>
		{/if}
	</div>

	{#if open}
		<div class="helper-body stack-sm">
			{#each DEVANAGARI_HELPER_GROUPS as group (group.id)}
				<div class="helper-group">
					<span class="helper-group-label">
						{pickText(prefs.locale, group.labelEn, group.labelNe)}
					</span>
					<div class="helper-keys">
						{#each group.chars as item (item.char)}
							<button
								type="button"
								class="helper-key deva"
								title={item.title}
								aria-label={`Insert ${item.title}`}
								onmousedown={(event) => event.preventDefault()}
								onclick={() => onInsert(item.char)}
							>
								{item.char}
							</button>
						{/each}
					</div>
				</div>
			{/each}
		</div>
	{/if}
</div>

<style>
	.helper-wrap {
		border: 1px solid var(--border);
		border-radius: var(--radius-sm);
		background: var(--bg-subtle);
		padding: 0.55rem 0.75rem;
	}

	.helper-header {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		justify-content: space-between;
		gap: 0.5rem;
	}

	.helper-toggle {
		display: inline-flex;
		align-items: center;
		gap: 0.45rem;
		padding: 0.2rem 0.35rem;
		border: 0;
		background: transparent;
		color: var(--text);
		font-family: inherit;
		font-size: 0.85rem;
		font-weight: 650;
		cursor: pointer;
	}

	.helper-icon {
		display: inline-grid;
		place-items: center;
		width: 22px;
		height: 22px;
		border-radius: 6px;
		background: var(--accent-soft);
		color: var(--accent);
		font-size: 0.85rem;
		font-weight: 800;
		line-height: 1;
	}

	.helper-caret {
		font-size: 0.7rem;
		color: var(--text-muted);
	}

	.helper-body {
		margin-top: 0.65rem;
		padding-top: 0.65rem;
		border-top: 1px solid var(--border);
	}

	.helper-group {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: 0.45rem;
	}

	.helper-group-label {
		font-size: 0.76rem;
		font-weight: 700;
		color: var(--text-muted);
		min-width: 145px;
	}

	.helper-keys {
		display: flex;
		flex-wrap: wrap;
		gap: 0.32rem;
	}

	.helper-key {
		min-width: 34px;
		height: 34px;
		padding: 0 0.45rem;
		border-radius: 7px;
		border: 1px solid var(--border-strong);
		background: var(--bg-elevated);
		color: var(--text);
		font-size: 1rem;
		font-weight: 650;
		line-height: 1;
		cursor: pointer;
		transition:
			border-color 0.12s ease,
			background-color 0.12s ease;
	}

	.helper-key:hover {
		border-color: var(--accent);
		background: var(--accent-soft);
		color: var(--accent);
	}
</style>
