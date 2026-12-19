<script lang="ts">
	import { transliterateSentence } from '$lib/engine/transliterator';
	import { pickText } from '$lib/i18n';
	import { usePreferences } from '$lib/preferences.svelte';

	const prefs = usePreferences();

	let inputText = $state('aaja office jaana ali dhila hunchha');
	let overrides = $state<Record<number, string>>({});
	let selectedTokenIndex = $state<number | null>(null);
	let copied = $state(false);

	const result = $derived(transliterateSentence(inputText, overrides));

	const wordTokens = $derived(
		result.tokens
			.map((token, idx) => ({ token, idx }))
			.filter((entry) => entry.token.isWord)
	);

	const activeTokenEntry = $derived.by(() => {
		if (wordTokens.length === 0) return null;
		if (selectedTokenIndex !== null) {
			const match = wordTokens.find((entry) => entry.idx === selectedTokenIndex);
			if (match) return match;
		}
		return wordTokens[wordTokens.length - 1];
	});

	const presets = [
		{
			label: 'Mixed Nepali–English',
			text: 'aaja office jaana ali dhila hunchha'
		},
		{
			label: 'Chat Variants (xa / hunxa / janxu)',
			text: 'ramro xa, bholi ghar janxu, kaam hunxa'
		},
		{
			label: 'Greeting & Places',
			text: 'namaste nepal, kathmandu ra pokhara dherai ramro chha'
		},
		{
			label: 'Negation & Context',
			text: 'mero naam akshar ho, malai thaha chhaina'
		},
		{
			label: 'Bypassed Tokens',
			text: 'contact @akshar_np or https://akshar.org #nepal 2081'
		}
	];

	function setPreset(text: string) {
		inputText = text;
		overrides = {};
		selectedTokenIndex = null;
	}

	function handleInput(event: Event) {
		const target = event.currentTarget as HTMLTextAreaElement;
		inputText = target.value;
		overrides = {};
	}

	function selectCandidate(tokenIdx: number, text: string) {
		overrides = { ...overrides, [tokenIdx]: text };
		selectedTokenIndex = tokenIdx;
	}

	async function copyOutput() {
		if (!result.output || typeof navigator === 'undefined' || !navigator.clipboard) return;
		await navigator.clipboard.writeText(result.output);
		copied = true;
		setTimeout(() => (copied = false), 1800);
	}

	const reportHref = $derived.by(() => {
		const roman = activeTokenEntry?.token.raw ?? inputText.trim();
		const suggested = activeTokenEntry?.token.selected ?? result.output.trim();
		const params = new URLSearchParams();
		if (roman) params.set('roman', roman);
		if (suggested) params.set('suggested', suggested);
		return `/lab/transliteration?${params.toString()}`;
	});
</script>

<svelte:head>
	<title>Romanized Nepali Playground · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Interactive Engine Demo · 100% Client-Side</span>
		<h1>
			{pickText(prefs.locale, 'Romanized Nepali Playground', 'रोमनाइज्ड नेपाली प्रयोगशाला')}
		</h1>
		<p class="lead">
			Powered by a clean-room TypeScript implementation with automated parity tests matching
			Akshar’s KMP engine rules - including informal chat spellings (<code>chha / cha / xa</code>,
			<code>chhaina / xaina</code>, <code>hunchha / hunxa</code>, <code>janchhu / janxu</code>),
			bigram context, and Nepali–English code-switching. Nothing typed here is uploaded.
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="row-wrap">
		{#each presets as preset (preset.label)}
			<button type="button" class="btn btn-sm btn-secondary" onclick={() => setPreset(preset.text)}>
				{preset.label}
			</button>
		{/each}
	</div>

	<div class="grid-2">
		<div class="card stack-sm">
			<div class="row-wrap" style="justify-content: space-between;">
				<label for="playground-roman" style="font-weight: 700;">Romanized Nepali Input</label>
				<button
					type="button"
					class="btn btn-sm btn-ghost"
					onclick={() => {
						inputText = '';
						overrides = {};
						selectedTokenIndex = null;
					}}
				>
					Clear
				</button>
			</div>

			<textarea
				id="playground-roman"
				rows="5"
				value={inputText}
				oninput={handleInput}
				placeholder="Type Romanized Nepali here... e.g. namaste, kathmandu, aaja office jaana ali dhila hunchha"
				spellcheck="false"
			></textarea>

			<div class="stack-sm">
				<span class="form-hint">Click any word below to inspect &amp; switch its Devanagari candidates:</span>
				<div class="row-wrap">
					{#each wordTokens as entry (entry.idx)}
						<button
							type="button"
							class={`token-chip ${activeTokenEntry?.idx === entry.idx ? 'selected' : ''}`}
							onclick={() => (selectedTokenIndex = entry.idx)}
						>
							<span class="token-latin">{entry.token.raw}</span>
							<span>→</span>
							<span class="deva">{entry.token.selected}</span>
						</button>
					{/each}
				</div>
			</div>
		</div>

		<div class="card stack-md">
			<div class="row-wrap" style="justify-content: space-between;">
				<h2 style="font-size: 1.08rem; margin: 0;">Live Devanagari Output</h2>
				<div class="row-wrap">
					<button type="button" class="btn btn-sm btn-secondary" onclick={copyOutput}>
						{copied ? 'Copied ✓' : 'Copy Nepali'}
					</button>
					<a href={reportHref} class="btn btn-sm btn-ghost" title="Voluntarily submit a correction to Akshar Lab">
						Report wrong output →
					</a>
				</div>
			</div>

			<div class="live-output deva" aria-live="polite">
				{#if result.output}
					{result.output}
				{:else}
					<span style="color: var(--text-muted); font-size: 1rem;">
						Devanagari output appears live as you type…
					</span>
				{/if}
			</div>

			{#if activeTokenEntry}
				<div class="card-subtle stack-sm">
					<div class="row-wrap" style="justify-content: space-between;">
						<span style="font-size: 0.85rem; font-weight: 700;">
							Candidates for <code>{activeTokenEntry.token.raw}</code>
						</span>
						<span class="form-hint">Tap to override word</span>
					</div>
					<div class="candidate-strip">
						{#each activeTokenEntry.token.candidates as candidate (candidate.text)}
							<button
								type="button"
								class={`candidate-pill deva ${activeTokenEntry.token.selected === candidate.text ? 'active' : ''}`}
								onclick={() => selectCandidate(activeTokenEntry.idx, candidate.text)}
							>
								{candidate.text}
								{#if candidate.isVerbatim}
									<span class="cand-tag">Latin</span>
								{/if}
							</button>
						{/each}
					</div>
				</div>
			{/if}
		</div>
	</div>

	<div class="callout callout-forest row-wrap" style="justify-content: space-between;">
		<div style="max-width: 72ch;">
			<strong>Zero Tracking &amp; Voluntary Feedback:</strong> All transliteration runs locally inside
			your browser tab. Nothing is logged or transmitted unless you explicitly click
			<strong>Report wrong output</strong> and choose to submit a CC0-1.0 improvement in Akshar Lab.
		</div>
		<a href={reportHref} class="btn btn-sm btn-primary">Improve this mapping in Lab</a>
	</div>
</section>

<style>
	.live-output {
		min-height: 128px;
		padding: 1.1rem 1.2rem;
		border-radius: var(--radius-sm);
		background: var(--bg-subtle);
		border: 1px solid var(--border);
		font-size: 1.55rem;
		font-weight: 600;
		color: var(--text);
		white-space: pre-wrap;
		word-break: break-word;
	}

	.token-chip {
		display: inline-flex;
		align-items: center;
		gap: 0.32rem;
		padding: 0.28rem 0.62rem;
		border-radius: 8px;
		border: 1px solid var(--border-strong);
		background: var(--bg-subtle);
		color: var(--text);
		font-family: inherit;
		font-size: 0.85rem;
		cursor: pointer;
	}

	.token-chip.selected {
		border-color: var(--accent);
		background: var(--accent-soft);
	}

	.token-latin {
		font-family: var(--font-mono);
		font-size: 0.8rem;
		color: var(--text-muted);
	}

	.cand-tag {
		font-size: 0.68rem;
		text-transform: uppercase;
		opacity: 0.78;
		margin-left: 0.25rem;
	}
</style>
