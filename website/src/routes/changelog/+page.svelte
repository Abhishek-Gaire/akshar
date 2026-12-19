<script lang="ts">
	import type { PageData } from './$types';
	import { CURRENT_RELEASE_TAG, githubBlobUrl, releasePageUrl } from '$lib/releases';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();
</script>

<svelte:head>
	<title>Changelog · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Release History</span>
		<h1>Changelog</h1>
		<p class="lead">
			Synchronized with <code>CHANGELOG.md</code> and official GitHub Releases. Every release entry
			distinguishes verified shipped functionality from active work in progress.
		</p>
	</div>
</section>

<section class="container stack-lg">
	<article class="card stack-sm">
		<div class="row-wrap" style="justify-content: space-between;">
			<h2 style="margin: 0;">Unreleased - Phase 2/3 &amp; Akshar Ecosystem</h2>
			<span class="badge badge-amber">Active Development</span>
		</div>
		<ul class="clean-list">
			<li>Expanded <code>:core:nepali-linguistics</code> with external dictionary loading (<code>AksharDictionaryLoader</code>), conservative autocorrection (<code>NepaliAutocorrectEngine</code>), personal dictionary overlay (<code>UserLexiconOverlay</code>), English word engine (<code>EnglishWordEngine</code>), <code>BikramSambatCalendar</code>, <code>PreetiUnicodeConverter</code>, and <code>NepaliSnippets</code>.</li>
			<li>Launched the bilingual <strong>Akshar Website &amp; Akshar Language Lab</strong> (SvelteKit 2 + Svelte 5 + PostgreSQL + Docker) featuring the browser Romanized Nepali Playground, CC0-1.0 submission forms, community verification queue, and protected admin moderation &amp; verified-only JSONL export.</li>
			<li>Established open Corpus governance, reproducible Benchmark methodology, and cross-platform SDK packaging documentation.</li>
		</ul>
	</article>

	<article class="card stack-sm">
		<div class="row-wrap" style="justify-content: space-between;">
			<h2 style="margin: 0;">{CURRENT_RELEASE_TAG} - Functional Android Alpha (Phase 1)</h2>
			<div class="row-wrap">
				<span class="badge badge-forest">Published Pre-Release</span>
				<a
					href={releasePageUrl(data.siteConfig.githubRepoUrl)}
					target="_blank"
					rel="noopener noreferrer"
					class="btn btn-sm btn-secondary"
				>
					GitHub Release ↗
				</a>
			</div>
		</div>
		<ul class="clean-list">
			<li>Published verified <strong>Strict Offline Edition</strong> (<code>akshar-v0.1.0-alpha.1-offline-debug.apk</code>, zero <code>INTERNET</code> permission) and <strong>Full Edition</strong> (<code>akshar-v0.1.0-alpha.1-full-debug.apk</code>) with SHA-256 checksums.</li>
			<li>Implemented shared KMP core <code>:core:nepali-linguistics</code> (Devanagari NFC composition, code-point-step deletion preserving atomic emoji ZWJ deletion, 47-key Bakaman + 11 Preeti shift overrides, provisional starter lexicon &amp; Romanized phonetic lattice).</li>
			<li>Shipped Traditional Bakaman, Preeti half-consonant mode, Romanized Nepali, Direct Nepali Alphabet, English QWERTY, dedicated Nepali numeral/symbol sets, 4 original Nepali Snygg themes, and 1,015/1,015 Nepali companion UI translations.</li>
			<li>Fixed upstream Devanagari IME issues (locale capitalization, composing state, multi-codepoint conjunct keys, phantom spacing after combining marks) and removed license-conflicting <code>han.sqlite3</code>.</li>
		</ul>
	</article>

	<article class="card stack-sm">
		<div class="row-wrap" style="justify-content: space-between;">
			<h2 style="margin: 0;">Phase 0 - Project Foundation</h2>
			<span class="badge">Completed</span>
		</div>
		<ul class="clean-list">
			<li>Initialized Akshar derived from FlorisBoard commit <code>2a44855c</code> preserving full upstream Git history, Apache-2.0 notices, and upstream attribution.</li>
			<li>Authored public governance, privacy, security, licensing, AI policy, threat model, Bakaman layout specification JSON, and ADRs 0001–0004.</li>
		</ul>
	</article>

	<div>
		<a
			href={githubBlobUrl(data.siteConfig.githubRepoUrl, 'CHANGELOG.md')}
			target="_blank"
			rel="noopener noreferrer"
			class="btn btn-secondary"
		>
			Read Full CHANGELOG.md on GitHub ↗
		</a>
	</div>
</section>

<style>
	.clean-list {
		margin: 0;
		padding-left: 1.2rem;
		display: flex;
		flex-direction: column;
		gap: 0.45rem;
		color: var(--text-muted);
		font-size: 0.93rem;
	}
</style>
