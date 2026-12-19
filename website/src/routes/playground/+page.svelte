<!--
  Copyright (C) 2026 The Akshar Contributors
  Licensed under the Apache License, Version 2.0
-->
<script lang="ts">
	import { page } from '$app/state';
	import { untrack } from 'svelte';
	import NepaliUnicodePhoneticPreview from '$lib/components/NepaliUnicodePhoneticPreview.svelte';
	import { transliterateSentence } from '$lib/engine/transliterator';
	import { pickText } from '$lib/i18n';
	import { buildPlaygroundReportUrl } from '$lib/playgroundReport';
	import { usePreferences } from '$lib/preferences.svelte';

	type PlaygroundTab = 'romanized' | 'phonetic';

	const prefs = usePreferences();

	function resolveTabFromUrl(params: URLSearchParams): PlaygroundTab {
		const raw = (params.get('tab') ?? params.get('mode') ?? '').toLowerCase();
		return raw === 'phonetic' || raw === 'unicode-phonetic' || raw === 'nepali_unicode_phonetic'
			? 'phonetic'
			: 'romanized';
	}

	let activeTab = $state<PlaygroundTab>(
		untrack(() => resolveTabFromUrl(page.url.searchParams))
	);

	$effect(() => {
		const queryTab = page.url.searchParams.get('tab') ?? page.url.searchParams.get('mode');
		if (queryTab) {
			activeTab = resolveTabFromUrl(page.url.searchParams);
		}
	});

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
			labelEn: 'Mixed Nepali-English',
			labelNe: 'मिश्रित नेपाली-अङ्ग्रेजी',
			text: 'aaja office jaana ali dhila hunchha'
		},
		{
			labelEn: 'Chat x -> छ & Sanskrit क्ष',
			labelNe: 'च्याट x -> छ र संस्कृत क्ष',
			text: 'kasto xa, malai thaha xaina, parikxa ra xetra ramro hunxa'
		},
		{
			labelEn: 'Vibhakti & Verbs',
			labelNe: 'विभक्ति र क्रिया',
			text: 'kathmanduko sathiharulai pokharama garnuhos, ramle gharma padhdai khayeko'
		},
		{
			labelEn: 'Context (pani / kam)',
			labelNe: 'सन्दर्भ (पानी/पनि, काम/कम)',
			text: 'piune pani chiso xa, ma pani nepalbata aauxa, mero kam dherai kam xa'
		},
		{
			labelEn: 'Bypassed Tokens',
			labelNe: 'बाइपास टोकन',
			text: 'contact @akshar_np or user@example.com at https://example.org/akshar #nepal 2081'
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
		const romanized = activeTokenEntry?.token.raw ?? inputText.trim();
		const observed = activeTokenEntry?.token.selected ?? result.output.trim();
		const context = inputText.trim();
		return buildPlaygroundReportUrl({ romanized, observed, context });
	});
</script>

<svelte:head>
	<title>Nepali Typing Playground · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">
			{pickText(
				prefs.locale,
				'Interactive Engine & Layout Demo · 100% Client-Side',
				'प्रत्यक्ष इन्जिन र लेआउट परीक्षण · १००% ब्राउजरमै अफलाइन'
			)}
		</span>
		<h1>
			{pickText(prefs.locale, 'Nepali Typing Playground', 'नेपाली टाइपिङ प्रयोगशाला')}
		</h1>
		<p class="lead">
			{pickText(
				prefs.locale,
				'Try both Akshar offline Romanized Nepali transliteration (hamro -> हाम्रो) and the Direct Nepali Unicode Phonetic 11-11-8 layout (ट ◌ौ ◌े र त य) directly in your browser. All Nepali layouts in Akshar output 100% standard NFC Unicode Devanagari - nothing typed here is ever uploaded.',
				'अक्षरको अफलाइन रोमनाइज्ड नेपाली ट्रान्सलिटरेसन (hamro -> हाम्रो) र प्रत्यक्ष नेपाली युनिकोड ध्वन्यात्मक ११-११-८ लेआउट (ट ◌ौ ◌े र त य) दुवै सिधै ब्राउजरमै परीक्षण गर्नुहोस्। अक्षरका सबै नेपाली लेआउटले १००% मानक NFC युनिकोड देवनागरी निकाल्छन् - यहाँ टाइप गरिएको कुनै पनि पाठ सर्भरमा पठाइँदैन।'
			)}
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="playground-switcher row-wrap" role="tablist" aria-label="Playground input modes">
		<button
			type="button"
			role="tab"
			aria-selected={activeTab === 'romanized'}
			class={`mode-tab ${activeTab === 'romanized' ? 'active' : ''}`}
			onclick={() => (activeTab = 'romanized')}
		>
			<span class="mode-tab-title">
				{pickText(prefs.locale, 'Romanized Transliteration', 'रोमनाइज्ड ट्रान्सलिटरेसन')}
			</span>
			<span class="mode-tab-sub deva">hamro -> हाम्रो · nepali_romanized</span>
		</button>

		<button
			type="button"
			role="tab"
			aria-selected={activeTab === 'phonetic'}
			class={`mode-tab ${activeTab === 'phonetic' ? 'active' : ''}`}
			onclick={() => (activeTab = 'phonetic')}
		>
			<span class="mode-tab-title">
				{pickText(
					prefs.locale,
					'Direct Unicode Phonetic (60 Keys)',
					'प्रत्यक्ष युनिकोड ध्वन्यात्मक (६० कुञ्जी)'
				)}
			</span>
			<span class="mode-tab-sub deva">ट ◌ौ ◌े र त य · nepali_unicode_phonetic</span>
		</button>

		<a href="/features" class="btn btn-sm btn-ghost" style="margin-left: auto;">
			{pickText(prefs.locale, 'Compare all 6 layouts ->', 'सबै ६ लेआउट तुलना ->')}
		</a>
	</div>

	{#if activeTab === 'romanized'}
		<div class="stack-lg" role="tabpanel">
			<div class="row-wrap">
				{#each presets as preset (preset.labelEn)}
					<button
						type="button"
						class="btn btn-sm btn-secondary"
						onclick={() => setPreset(preset.text)}
					>
						{pickText(prefs.locale, preset.labelEn, preset.labelNe)}
					</button>
				{/each}
			</div>

			<div class="grid-2">
				<div class="card stack-sm">
					<div class="row-wrap" style="justify-content: space-between;">
						<label for="playground-roman" style="font-weight: 700;">
							{pickText(prefs.locale, 'Romanized Nepali Input', 'रोमनाइज्ड नेपाली इनपुट')}
						</label>
						<button
							type="button"
							class="btn btn-sm btn-ghost"
							onclick={() => {
								inputText = '';
								overrides = {};
								selectedTokenIndex = null;
							}}
						>
							{pickText(prefs.locale, 'Clear', 'मेटाउनुहोस्')}
						</button>
					</div>

					<textarea
						id="playground-roman"
						rows="5"
						value={inputText}
						oninput={handleInput}
						placeholder="Type Romanized Nepali here... e.g. kasto xa, kathmanduko sathiharulai, piune pani, aaja office jaana ali dhila hunchha"
						spellcheck="false"
					></textarea>

					<div class="stack-sm">
						<span class="form-hint">
							{pickText(
								prefs.locale,
								'Click any word below to inspect candidates or select it for reporting:',
								'विकल्प हेर्न वा सुधार रिपोर्ट गर्न तलको कुनै पनि शब्दमा क्लिक गर्नुहोस्:'
							)}
						</span>
						<div class="row-wrap">
							{#each wordTokens as entry (entry.idx)}
								<button
									type="button"
									class={`token-chip ${activeTokenEntry?.idx === entry.idx ? 'selected' : ''}`}
									onclick={() => (selectedTokenIndex = entry.idx)}
								>
									<span class="token-latin">{entry.token.raw}</span>
									<span>-></span>
									<span class="deva">{entry.token.selected}</span>
								</button>
							{/each}
						</div>
					</div>
				</div>

				<div class="card stack-md">
					<div class="row-wrap" style="justify-content: space-between;">
						<h2 style="font-size: 1.08rem; margin: 0;">
							{pickText(prefs.locale, 'Live Devanagari Output', 'प्रत्यक्ष देवनागरी नतिजा')}
						</h2>
						<div class="row-wrap">
							<button type="button" class="btn btn-sm btn-secondary" onclick={copyOutput}>
								{copied
									? pickText(prefs.locale, 'Copied ✓', 'कपी भयो ✓')
									: pickText(prefs.locale, 'Copy Nepali', 'नेपाली कपी')}
							</button>
							<a
								href={reportHref}
								class="btn btn-sm btn-primary"
								title="Open Akshar Lab pre-filled with this word so you can review, enter the correction, and opt in under CC0-1.0"
							>
								{pickText(
									prefs.locale,
									'Report Incorrect Transliteration',
									'गलत रोमनाइज्ड रिपोर्ट गर्नुहोस्'
								)}
							</a>
						</div>
					</div>

					<div class="live-output deva" aria-live="polite">
						{#if result.output}
							{result.output}
						{:else}
							<span style="color: var(--text-muted); font-size: 1rem;">
								{pickText(
									prefs.locale,
									'Devanagari output appears live as you type...',
									'टाइप गर्दा देवनागरी नतिजा तुरुन्त यहाँ देखिन्छ...'
								)}
							</span>
						{/if}
					</div>

					{#if activeTokenEntry}
						<div class="card-subtle stack-sm">
							<div class="row-wrap" style="justify-content: space-between;">
								<span style="font-size: 0.85rem; font-weight: 700;">
									{pickText(prefs.locale, 'Candidates for', 'विकल्पहरू:')}
									<code>{activeTokenEntry.token.raw}</code>
								</span>
								<span class="form-hint">
									{pickText(prefs.locale, 'Tap to override word', 'शब्द बदल्न थिच्नुहोस्')}
								</span>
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
							<div class="row-wrap" style="justify-content: space-between; padding-top: 0.25rem;">
								<span class="form-hint">
									{pickText(
										prefs.locale,
										`Spotted a wrong mapping for "${activeTokenEntry.token.raw}" -> "${activeTokenEntry.token.selected}"?`,
										`"${activeTokenEntry.token.raw}" -> "${activeTokenEntry.token.selected}" गलत देखियो?`
									)}
								</span>
								<a href={reportHref} class="btn btn-sm btn-ghost">
									{pickText(
										prefs.locale,
										'Report this word in Lab ->',
										'ल्याबमा सुधार पठाउनुहोस् ->'
									)}
								</a>
							</div>
						</div>
					{/if}
				</div>
			</div>

			<div class="callout callout-forest row-wrap" style="justify-content: space-between;">
				<div style="max-width: 72ch;">
					<strong>
						{pickText(
							prefs.locale,
							'Zero Tracking & Explicit Review Gate:',
							'शून्य ट्र्याकिङ र स्पष्ट मानव प्रमाणीकरण:'
						)}
					</strong>
					{pickText(
						prefs.locale,
						' All transliteration runs locally inside your browser tab. Clicking Report Incorrect Transliteration only opens the Akshar Lab form pre-filled with the selected word and context - nothing is ever submitted until you review it, enter the correct Devanagari spelling, and explicitly accept CC0-1.0 consent.',
						' सबै रोमनाइज्ड रूपान्तरण तपाईंको ब्राउजरभित्रै स्थानीय रूपमा चल्छ। रिपोर्ट बटन थिच्दा अक्षर ल्याब फारम पूर्व-भरेर खुल्छ - तपाईंले सही देवनागरी लेखेर CC0-1.0 सहमति नदिएसम्म केही पनि पठाइँदैन।'
					)}
				</div>
				<a href={reportHref} class="btn btn-sm btn-primary">
					{pickText(
						prefs.locale,
						'Report Incorrect Transliteration',
						'गलत रोमनाइज्ड रिपोर्ट गर्नुहोस्'
					)}
				</a>
			</div>
		</div>
	{:else}
		<div class="stack-md" role="tabpanel">
			<NepaliUnicodePhoneticPreview />
			<div class="callout callout-forest">
				<strong>
					{pickText(
						prefs.locale,
						'Same Standard Unicode Across Every Nepali Layout:',
						'सबै नेपाली लेआउटमा एउटै मानक युनिकोड:'
					)}
				</strong>
				{pickText(
					prefs.locale,
					' Whether you use Romanized Transliteration, Direct Unicode Phonetic, Traditional Bakaman, Preeti / Bakaman, or Alphabet in Akshar, every Nepali layout emits standard NFC Unicode Devanagari text - only the key arrangement and input method change.',
					' अक्षरमा तपाईंले रोमनाइज्ड, प्रत्यक्ष युनिकोड ध्वन्यात्मक, परम्परागत बकमान, प्रीति / बकमान वा वर्णमाला जुनसुकै लेआउट प्रयोग गरे पनि सबैले मानक NFC युनिकोड देवनागरी पाठ नै निकाल्छन् - केवल कुञ्जी व्यवस्था र टाइप गर्ने तरिका मात्र फरक हुन्छ।'
				)}
			</div>
		</div>
	{/if}
</section>

<style>
	.playground-switcher {
		padding: 0.45rem;
		border-radius: var(--radius-md);
		border: 1px solid var(--border);
		background: var(--bg-subtle);
		gap: 0.5rem;
	}

	.mode-tab {
		display: flex;
		flex-direction: column;
		align-items: flex-start;
		gap: 0.12rem;
		padding: 0.58rem 0.95rem;
		border-radius: var(--radius-sm);
		border: 1px solid transparent;
		background: transparent;
		color: var(--text);
		font-family: inherit;
		text-align: left;
		cursor: pointer;
		transition:
			background-color 0.12s ease,
			border-color 0.12s ease,
			box-shadow 0.12s ease;
	}

	.mode-tab:hover {
		background: var(--bg-elevated);
		border-color: var(--border-strong);
	}

	.mode-tab.active {
		background: var(--bg-elevated);
		border-color: var(--accent);
		box-shadow: 0 0 0 2px var(--accent-soft);
	}

	.mode-tab-title {
		font-size: 0.95rem;
		font-weight: 750;
		color: var(--text);
	}

	.mode-tab.active .mode-tab-title {
		color: var(--accent);
	}

	.mode-tab-sub {
		font-size: 0.78rem;
		color: var(--text-muted);
		line-height: 1.3;
	}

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
