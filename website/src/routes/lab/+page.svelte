<!--
  Copyright (C) 2026 The Akshar Contributors
  Licensed under the Apache License, Version 2.0
-->
<script lang="ts">
	import type { PageData } from './$types';
	import { pickText } from '$lib/i18n';
	import { usePreferences } from '$lib/preferences.svelte';
	import { githubBlobUrl } from '$lib/releases';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();
	const prefs = usePreferences();

	const stages = [
		{ step: '1', name: 'Submission', desc: 'Voluntary CC0-1.0 entry via Akshar Lab forms' },
		{ step: '2', name: 'Validation', desc: 'NFC normalization, PII blocking, spam & duplicate checks' },
		{ step: '3', name: 'Community Verification', desc: '3 independent peer confirmations or maintainer review' },
		{ step: '4', name: 'Akshar Corpus', desc: 'Verified-only JSONL export audited into open dataset' },
		{ step: '5', name: 'Akshar Engine', desc: 'Compiled offline into Android, iOS & SDK lexicons' }
	];
</script>

<svelte:head>
	<title>Akshar Language Lab · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Community Linguistic Infrastructure · CC0-1.0</span>
		<h1>{pickText(prefs.locale, 'Akshar Language Lab', 'अक्षर भाषा ल्याब')}</h1>
		<p class="lead">
			Help build an open, privacy-respecting Nepali linguistic dataset. Every Romanized variant,
			dictionary entry, and natural sentence you voluntarily contribute here strengthens offline
			Nepali typing for everyone - without ever collecting private keyboard keystrokes.
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="grid-4">
		<div class="card">
			<div class="stat-value">{data.stats.verified}</div>
			<div class="stat-label">Verified Contributions</div>
		</div>
		<div class="card">
			<div class="stat-value">{data.stats.pending}</div>
			<div class="stat-label">Awaiting Verification</div>
		</div>
		<div class="card">
			<div class="stat-value">{data.stats.disputed}</div>
			<div class="stat-label">Disputed (Maintainer Review)</div>
		</div>
		<div class="card">
			<div class="stat-value">{data.stats.total}</div>
			<div class="stat-label">Total Lab Records</div>
		</div>
	</div>

	<div class="card stack-md">
		<div class="row-wrap" style="justify-content: space-between;">
			<h2 style="margin: 0;">How Contributions Flow Into Akshar</h2>
			<span class="badge badge-forest">Storage: {data.stats.storageMode === 'postgres' ? 'PostgreSQL' : 'In-Memory Dev Store'}</span>
		</div>
		<div class="pipeline-grid">
			{#each stages as s (s.step)}
				<div class="card-subtle stack-sm">
					<span class="badge badge-crimson" style="align-self: flex-start;">Step {s.step}</span>
					<strong>{s.name}</strong>
					<p style="margin: 0; font-size: 0.86rem;">{s.desc}</p>
				</div>
			{/each}
		</div>
	</div>

	<div class="grid-2">
		<article class="card stack-sm">
			<span class="badge badge-crimson" style="align-self: flex-start;">
				{data.stats.byKind.transliteration} entries
			</span>
			<h3>Transliteration Pairs</h3>
			<p>
				Submit Romanized Nepali inputs with their exact Devanagari equivalents and informal chat
				variants (e.g., <code>chha, cha, xa → छ</code> or <code>hunchha, hunxa → हुन्छ</code>).
			</p>
			<div class="row-wrap">
				<a href="/lab/transliteration" class="btn btn-primary">Contribute Transliteration →</a>
			</div>
		</article>

		<article class="card stack-sm">
			<span class="badge badge-crimson" style="align-self: flex-start;">
				{data.stats.byKind.dictionary} entries
			</span>
			<h3>Nepali Dictionary Words</h3>
			<p>
				Add everyday, regional, technical, or formal Nepali words with alternative spellings,
				part-of-speech/meaning, and natural usage examples.
			</p>
			<div class="row-wrap">
				<a href="/lab/dictionary" class="btn btn-primary">Contribute Word →</a>
			</div>
		</article>

		<article class="card stack-sm">
			<span class="badge badge-crimson" style="align-self: flex-start;">
				{data.stats.byKind.sentence} entries
			</span>
			<h3>Natural Nepali Sentences</h3>
			<p>
				Contribute parallel Romanized + Devanagari sentences tagged as everyday, colloquial,
				formal, mixed Nepali-English, or geography to strengthen context and evaluation sets.
			</p>
			<div class="row-wrap">
				<a href="/lab/sentences" class="btn btn-primary">Contribute Sentence →</a>
			</div>
		</article>

		<article class="card stack-sm">
			<span class="badge badge-forest" style="align-self: flex-start;">
				{data.stats.pending} pending
			</span>
			<h3>Community Verification Queue</h3>
			<p>
				Compare Romanized input and proposed Devanagari side-by-side - Verify (सही) accurate
				entries, suggest Needs Correction (सुधार), or Reject / Flag (अस्वीकार) invalid spam or PII.
			</p>
			<div class="row-wrap">
				<a href="/lab/verify" class="btn btn-secondary">Open Verification Queue →</a>
			</div>
		</article>
	</div>

	<div class="callout callout-forest stack-sm">
		<h3>Why CC0-1.0 Public Domain Dedication?</h3>
		<p style="margin: 0;">
			All Akshar Lab submissions require explicit <strong>CC0-1.0 (No Rights Reserved)</strong>
			consent so verified Nepali language data can be freely compiled into offline dictionaries,
			shared across Android/iOS/desktop open-source keyboards, and used by Nepali NLP researchers
			without license-incompatibility friction. Never submit copyrighted articles, personal names,
			phone numbers, emails, or private messages. Read our
			<a
				href={githubBlobUrl(data.siteConfig.githubRepoUrl, 'docs/LAB_MODERATION.md')}
				target="_blank"
				rel="noopener noreferrer"
			>
				Lab Moderation Policy ↗
			</a>.
		</p>
	</div>

	{#if data.recentVerified.length > 0}
		<div class="stack-md">
			<div class="row-wrap" style="justify-content: space-between;">
				<h2 style="margin: 0;">Recently Verified Entries</h2>
				<a href="/lab/verify?status=verified" class="btn btn-sm btn-ghost">View all verified →</a>
			</div>
			<div class="grid-3">
				{#each data.recentVerified as item (item.id)}
					<div class="card stack-sm">
						<div class="row-wrap" style="justify-content: space-between;">
							<span class="badge">{item.kind}</span>
							<span class="badge badge-forest">verified ({item.confirmCount})</span>
						</div>
						<div class="deva" style="font-size: 1.25rem; font-weight: 700;">
							{item.devanagariText}
						</div>
						{#if item.romanizedInput}
							<div><code>{item.romanizedInput}</code></div>
						{/if}
						{#if item.alternativeSpellings.length > 0}
							<div class="form-hint">Variants: {item.alternativeSpellings.join(', ')}</div>
						{/if}
					</div>
				{/each}
			</div>
		</div>
	{/if}
</section>

<style>
	.pipeline-grid {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(175px, 1fr));
		gap: 0.85rem;
	}
</style>
