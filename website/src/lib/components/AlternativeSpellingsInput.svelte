<!--
  Copyright (C) 2026 The Akshar Contributors
  Licensed under the Apache License, Version 2.0
-->
<script lang="ts">
	import { pickText } from '$lib/i18n';
	import { usePreferences } from '$lib/preferences.svelte';

	interface Props {
		id: string;
		label: string;
		hint?: string;
		placeholder?: string;
		maxItems?: number;
		maxLength?: number;
		deva?: boolean;
		items: string[];
		draft?: string;
	}

	let {
		id,
		label,
		hint = '',
		placeholder = 'e.g. cha, xa',
		maxItems = 12,
		maxLength = 80,
		deva = false,
		items = $bindable<string[]>([]),
		draft = $bindable('')
	}: Props = $props();

	const prefs = usePreferences();

	function addFromString(raw: string) {
		const parts = raw
			.split(/[,\n;|]+/)
			.map((s) => s.normalize('NFC').replace(/\s+/g, ' ').trim())
			.filter(Boolean);

		if (parts.length === 0) return;

		const existing = new Set(items.map((item) => item.toLowerCase()));
		const next = [...items];

		for (const part of parts) {
			if (next.length >= maxItems) break;
			const clipped = part.length > maxLength ? part.slice(0, maxLength) : part;
			const key = clipped.toLowerCase();
			if (existing.has(key)) continue;
			existing.add(key);
			next.push(clipped);
		}

		items = next;
	}

	function commitDraft() {
		if (!draft.trim()) {
			draft = '';
			return;
		}
		addFromString(draft);
		draft = '';
	}

	function removeAt(index: number) {
		items = items.filter((_, i) => i !== index);
	}

	function handleKeydown(event: KeyboardEvent) {
		if (event.key === 'Enter' || event.key === ',') {
			event.preventDefault();
			commitDraft();
		} else if (event.key === 'Backspace' && draft === '' && items.length > 0) {
			items = items.slice(0, -1);
		}
	}

	function handlePaste(event: ClipboardEvent) {
		const text = event.clipboardData?.getData('text') ?? '';
		if (/[,\n;|]/.test(text)) {
			event.preventDefault();
			addFromString(draft + text);
			draft = '';
		}
	}
</script>

<div class="form-field">
	<div class="chip-label-row">
		<label for={id}>{label}</label>
		<span class="form-hint">{items.length} / {maxItems}</span>
	</div>

	<div class="chip-box">
		{#if items.length > 0}
			<div class="chip-list" role="list" aria-label={label}>
				{#each items as item, idx (item.toLowerCase())}
					<span class={`alt-chip ${deva ? 'deva' : ''}`} role="listitem">
						<span>{item}</span>
						<button
							type="button"
							class="chip-remove"
							aria-label={`Remove ${item}`}
							onclick={() => removeAt(idx)}
						>
							×
						</button>
					</span>
				{/each}
			</div>
		{/if}

		<div class="chip-input-row">
			<input
				{id}
				type="text"
				class={deva ? 'deva' : ''}
				bind:value={draft}
				{placeholder}
				maxlength={maxLength}
				disabled={items.length >= maxItems}
				onkeydown={handleKeydown}
				onpaste={handlePaste}
				onblur={commitDraft}
			/>
			<button
				type="button"
				class="btn btn-sm btn-secondary"
				onclick={commitDraft}
				disabled={!draft.trim() || items.length >= maxItems}
			>
				{pickText(prefs.locale, '+ Add', '+ थप्नुहोस्')}
			</button>
		</div>
	</div>

	{#if hint}
		<span class="form-hint">{hint}</span>
	{/if}
</div>

<style>
	.chip-label-row {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: 0.5rem;
	}

	.chip-box {
		display: flex;
		flex-direction: column;
		gap: 0.55rem;
		padding: 0.65rem;
		border: 1px solid var(--border-strong);
		border-radius: var(--radius-sm);
		background: var(--bg-subtle);
	}

	.chip-list {
		display: flex;
		flex-wrap: wrap;
		gap: 0.42rem;
	}

	.alt-chip {
		display: inline-flex;
		align-items: center;
		gap: 0.35rem;
		padding: 0.22rem 0.58rem;
		border-radius: 999px;
		background: var(--bg-elevated);
		border: 1px solid var(--border-strong);
		font-size: 0.88rem;
		font-weight: 600;
		color: var(--text);
	}

	.chip-remove {
		display: inline-flex;
		align-items: center;
		justify-content: center;
		width: 18px;
		height: 18px;
		padding: 0;
		border: 0;
		border-radius: 999px;
		background: var(--accent-soft);
		color: var(--accent);
		font-size: 0.9rem;
		font-weight: 700;
		line-height: 1;
		cursor: pointer;
	}

	.chip-remove:hover {
		background: var(--accent);
		color: #ffffff;
	}

	.chip-input-row {
		display: flex;
		gap: 0.5rem;
		align-items: center;
	}

	.chip-input-row input {
		flex: 1;
	}
</style>
