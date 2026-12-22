<script lang="ts">
	import type { PageData } from './$types';
	import { githubBlobUrl } from '$lib/releases';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();

	const licenseRows = [
		{
			component: 'Akshar Keyboard, KMP Engine, SDK & Website',
			license: 'Apache License 2.0',
			attribution: 'Copyright 2026 The Akshar Contributors',
			notes: 'Permissive open-source software license with patent grant and NOTICE preservation.'
		},
		{
			component: 'Upstream FlorisBoard Base',
			license: 'Apache License 2.0',
			attribution: 'Copyright 2020–2026 The FlorisBoard Contributors',
			notes: 'Full upstream Git history and NOTICE file preserved from commit 2a44855c.'
		},
		{
			component: 'LibreOffice / Madan Puraskar Pustakalaya (MPP) ne_NP Hunspell',
			license: 'LGPL-2.1',
			attribution: 'Madan Puraskar Pustakalaya / LibreOffice ne_NP Dictionary',
			notes: 'Maintained as a cleanly separated external dictionary data module (~50k words).'
		},
		{
			component: 'SCOWL English Wordlist (en_US)',
			license: 'MIT-like / Permissive BSD',
			attribution: 'Kevin Atkinson & SCOWL Contributors',
			notes: 'Verified open English vocabulary (~58k words) for bilingual code-switching.'
		},
		{
			component: 'Unicode CLDR v48 Emoji Data',
			license: 'Unicode License v3',
			attribution: 'Copyright © 1991–2026 Unicode, Inc.',
			notes: 'Powers emoji metadata and Nepali emoji annotations.'
		},
		{
			component: 'University of Leipzig Nepali Corpus (nep_news_2020_100K)',
			license: 'CC-BY-4.0',
			attribution: 'University of Leipzig Corpora Collection',
			notes: 'Aggregate word frequencies (20,493) and adjacent word-pair bigrams (12,000) only; zero raw sentences bundled.'
		},
		{
			component: 'Extended Nepali Headword & Word-Form Vocabulary (AKD1 Offline Supplement)',
			license: 'Unknown Data License (Owner-Authorized)',
			attribution: 'bikashpadhikari/nepali-brihat-sabdakosh-json (headwords and definition-derived word forms only)',
			notes: 'Word forms only (113,403 headwords + 61,010 definition-derived word forms + 14 compounds + 9,966 MWEs; zero definitions/editorial text; owner decisions 2026-12-19 and 2026-12-22); explicitly excluded from the pure-FOSS Official F-Droid.org build recipe.'
		},
		{
			component: 'Devanagari Display Fonts for Artistic Stickers (Yatra One, Kalam Bold, Rozha One)',
			license: 'SIL OFL 1.1',
			attribution: 'Indian Type Foundry & Catherine Leigh Schmidt (via Google Fonts)',
			notes: 'Three unmodified .ttf font files under app/src/main/res/font/ powering offline artistic Devanagari stickers; audited in ASSET_PROVENANCE.json.'
		},
		{
			component: 'NikitHamal/transliteration Reference & Benchmarking Scripts',
			license: 'MIT License',
			attribution: 'Copyright Nikit Hamal',
			notes: 'Preserved MIT attribution in NOTICE, in-app notice.txt, and THIRD_PARTY_NOTICES.md; zero third-party model weights bundled.'
		},
		{
			component: 'Akshar Language Lab Community Corpus',
			license: 'CC0-1.0 Public Domain',
			attribution: 'Akshar Lab Community Contributors',
			notes: 'Explicitly dedicated public-domain linguistic pairs, words, and sentences.'
		}
	];
</script>

<svelte:head>
	<title>Licenses &amp; Notices · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Open-Source Compliance</span>
		<h1>Licenses &amp; Attribution Notices</h1>
		<p class="lead">
			Strict license hygiene across software, upstream keyboard code, and third-party linguistic
			datasets. No incompatible copyleft mixing, no proprietary dictionaries, and full upstream
			credit.
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="table-wrap">
		<table>
			<thead>
				<tr>
					<th>Component / Dataset</th>
					<th>License</th>
					<th>Attribution</th>
					<th>Compliance Notes</th>
				</tr>
			</thead>
			<tbody>
				{#each licenseRows as row (row.component)}
					<tr>
						<td><strong>{row.component}</strong></td>
						<td><code>{row.license}</code></td>
						<td>{row.attribution}</td>
						<td>{row.notes}</td>
					</tr>
				{/each}
			</tbody>
		</table>
	</div>

	<div class="card stack-sm">
		<h2>Excerpt from <code>NOTICE</code></h2>
		<pre><code>Akshar (अक्षर)
"Your language. Your keyboard. Your privacy."
{data.siteConfig.githubRepoUrl}

Copyright 2026 The Akshar Contributors

This product is an independent derivative work based on FlorisBoard
(https://github.com/florisboard/florisboard, https://florisboard.org),
licensed under the Apache License, Version 2.0:

  Copyright 2020-2026 The FlorisBoard Contributors

Akshar is independently maintained and is not affiliated with, sponsored by,
or endorsed by the FlorisBoard project or its maintainers.</code></pre>
		<div class="row-wrap">
			<a
				href={githubBlobUrl(data.siteConfig.githubRepoUrl, 'LICENSE')}
				target="_blank"
				rel="noopener noreferrer"
				class="btn btn-sm btn-secondary"
			>
				LICENSE ↗
			</a>
			<a
				href={githubBlobUrl(data.siteConfig.githubRepoUrl, 'NOTICE')}
				target="_blank"
				rel="noopener noreferrer"
				class="btn btn-sm btn-secondary"
			>
				NOTICE ↗
			</a>
			<a
				href={githubBlobUrl(data.siteConfig.githubRepoUrl, 'THIRD_PARTY_NOTICES.md')}
				target="_blank"
				rel="noopener noreferrer"
				class="btn btn-sm btn-ghost"
			>
				THIRD_PARTY_NOTICES.md ↗
			</a>
		</div>
	</div>
</section>
