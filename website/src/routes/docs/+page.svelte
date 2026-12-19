<script lang="ts">
	import type { PageData } from './$types';
	import { githubBlobUrl } from '$lib/releases';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();

	const docGroups = [
		{
			category: 'Architecture & Engineering',
			items: [
				{
					title: 'ARCHITECTURE.md',
					path: 'docs/ARCHITECTURE.md',
					desc: 'End-to-end system architecture, KMP core boundaries, edition flavors, and IME composition pipeline.'
				},
				{
					title: 'LANGUAGE_ENGINE.md',
					path: 'docs/LANGUAGE_ENGINE.md',
					desc: 'Romanized transliteration lattice, phonetic keys, prediction scoring, and conservative autocorrection.'
				},
				{
					title: 'NEPALI_LAYOUTS.md',
					path: 'docs/NEPALI_LAYOUTS.md',
					desc: 'MPP/LTK Traditional Bakaman specification, Preeti half-consonant mode, and Direct Alphabet layout.'
				},
				{
					title: 'IOS.md',
					path: 'docs/IOS.md',
					desc: 'Apple XCFramework architecture, 30–60 MB Jetsam memory strategy, and no-Full-Access offline design.'
				}
			]
		},
		{
			category: 'Corpus, Lab & Benchmark Governance',
			items: [
				{
					title: 'CORPUS_GOVERNANCE.md',
					path: 'docs/CORPUS_GOVERNANCE.md',
					desc: 'Dataset provenance, CC0-1.0 rules, external LGPL-2.1 isolation, and quality review gates.'
				},
				{
					title: 'BENCHMARK_METHODOLOGY.md',
					path: 'docs/BENCHMARK_METHODOLOGY.md',
					desc: 'Human-verified Nepali ground truth, held-out evaluation splits, and fair comparative testing protocol.'
				},
				{
					title: 'LAB_MODERATION.md',
					path: 'docs/LAB_MODERATION.md',
					desc: 'Akshar Lab submission states, Turnstile & rate limits, PII filters, reviewer permissions, and export gate.'
				},
				{
					title: 'DATA_SOURCES.md',
					path: 'docs/DATA_SOURCES.md',
					desc: 'Complete audit of upstream and third-party linguistic resources (MPP ne_NP, SCOWL, Unicode CLDR v48).'
				}
			]
		},
		{
			category: 'Policies, Security & Community',
			items: [
				{
					title: 'AI_POLICY.md',
					path: 'AI_POLICY.md',
					desc: '“Built with AI. Maintained by humans. Open to everyone.” — transparency, accountability, and upstream respect.'
				},
				{
					title: 'THREAT_MODEL.md',
					path: 'docs/THREAT_MODEL.md',
					desc: 'IME threat model covering sensitive fields, clipboard hardening, .flex Zip-Slip/Zip-Bomb defense, and Lab security.'
				},
				{
					title: 'LICENSING.md & UPSTREAM.md',
					path: 'docs/LICENSING.md',
					desc: 'Apache-2.0 compliance, FlorisBoard attribution history, and third-party notices.'
				},
				{
					title: 'CONTRIBUTING.md',
					path: 'CONTRIBUTING.md',
					desc: 'How to submit PRs, report Bakaman/Romanized bugs, and run automated checks.'
				}
			]
		}
	];
</script>

<svelte:head>
	<title>Documentation Hub · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Open Technical Documentation</span>
		<h1>Documentation Hub</h1>
		<p class="lead">
			Every architectural decision, linguistic dataset provenance record, threat model, and
			moderation policy is versioned transparently in our public GitHub repository.
		</p>
	</div>
</section>

<section class="container stack-lg">
	{#each docGroups as group (group.category)}
		<div class="stack-md">
			<h2>{group.category}</h2>
			<div class="grid-2">
				{#each group.items as doc (doc.path)}
					<a
						href={githubBlobUrl(data.siteConfig.githubRepoUrl, doc.path)}
						target="_blank"
						rel="noopener noreferrer"
						class="card doc-card stack-sm"
					>
						<div class="row-wrap" style="justify-content: space-between;">
							<code>{doc.title}</code>
							<span>↗</span>
						</div>
						<p style="margin: 0; font-size: 0.92rem;">{doc.desc}</p>
					</a>
				{/each}
			</div>
		</div>
	{/each}

	<div class="card stack-md">
		<h2>Build From Source (Android &amp; Website)</h2>
		<div class="grid-2">
			<div class="stack-sm">
				<h3>Android Keyboard &amp; KMP Core</h3>
				<pre><code>git clone {data.siteConfig.githubRepoUrl}.git
cd akshar
./gradlew :core:nepali-linguistics:jvmTest
./gradlew :app:assembleOfflineDebug
./gradlew :app:assembleFullDebug</code></pre>
			</div>
			<div class="stack-sm">
				<h3>Akshar Website &amp; Language Lab</h3>
				<pre><code>cd website
cp .env.example .env
npm install
npm run check &amp;&amp; npm test
npm run dev</code></pre>
			</div>
		</div>
	</div>
</section>

<style>
	.doc-card {
		color: inherit;
		text-decoration: none;
		transition: border-color 0.14s ease;
	}

	.doc-card:hover {
		text-decoration: none;
		border-color: var(--accent);
	}
</style>
