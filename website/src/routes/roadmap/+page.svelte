<script lang="ts">
	import type { PageData } from './$types';
	import { githubBlobUrl } from '$lib/releases';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();

	const phases = [
		{
			phase: 'Phase 0 - Project Foundation',
			status: 'Completed',
			badge: 'badge-forest',
			items: [
				'Forked FlorisBoard commit 2a44855c preserving full upstream Git history and Apache-2.0 attribution.',
				'Established Akshar identity, coexistence package ID (org.akshar.keyboard), ADRs 0001–0004, threat model, and green GitHub Actions CI.'
			]
		},
		{
			phase: 'Phase 1 - Functional Android Alpha (v0.1.0-alpha.1)',
			status: 'Shipped (Pre-Release)',
			badge: 'badge-forest',
			items: [
				'Shipped :core:nepali-linguistics KMP core, Traditional Bakaman + Preeti shift mode, Romanized Nepali, Direct Alphabet, and English QWERTY.',
				'Shipped Strict Offline (CI-verified zero INTERNET) and Full debug APKs with SHA-256 checksums, 4 Nepali Snygg themes, and 1,015/1,015 Nepali UI strings.'
			]
		},
		{
			phase: 'Phase 2 & 3 - Language Intelligence, Productivity & Ecosystem Launch',
			status: 'In Progress',
			badge: 'badge-amber',
			items: [
				'External dictionary loader (MPP ne_NP ~50k LGPL-2.1 & SCOWL en_US ~58k), conservative autocorrection, personal dictionary overlay, Bikram Sambat & Preeti utilities.',
				'Launched Akshar Website, browser Romanized Playground, Akshar Language Lab (CC0-1.0), Corpus governance, Benchmark suite, and SDK packaging.'
			]
		},
		{
			phase: 'Phase 4 & 5 - Expressive Features, Device QA & Android v1.0',
			status: 'Planned',
			badge: '',
			items: [
				'Nepali CLDR emoji search, offline Nepali cultural stickers & text-to-sticker (SIL OFL-1.1 fonts), expandable toolbar, TalkBack Nepali accessibility.',
				'15+ Android app compatibility matrix, physical-device latency & comparative benchmarks, reproducible release signing, and F-Droid Strict Offline submission.'
			]
		},
		{
			phase: 'Phase 6–8 - Native iOS Foundation, TestFlight Beta & iOS v1.0',
			status: 'Planned',
			badge: '',
			items: [
				'Package :core:nepali-linguistics as NepaliLinguisticsKit.xcframework (iosArm64 + iosSimulatorArm64) profiled under Apple’s 30–60 MB Jetsam ceiling.',
				'Build native Swift UIInputViewController extension + SwiftUI companion app delivering offline Nepali typing without requiring “Allow Full Access”.'
			]
		}
	];
</script>

<svelte:head>
	<title>Roadmap · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Milestone-Driven Delivery</span>
		<h1>Ecosystem &amp; Keyboard Roadmap</h1>
		<p class="lead">
			Synchronized with verified repository progress. Every milestone is gated on linguistic
			accuracy, privacy invariants, and clean licensing - we never ship placeholder features or fake
			benchmarks to hit a date.
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="stack-md">
		{#each phases as p (p.phase)}
			<article class="card stack-sm">
				<div class="row-wrap" style="justify-content: space-between;">
					<h2 style="font-size: 1.25rem; margin: 0;">{p.phase}</h2>
					<span class={`badge ${p.badge}`}>{p.status}</span>
				</div>
				<ul class="clean-list">
					{#each p.items as item (item)}
						<li>{item}</li>
					{/each}
				</ul>
			</article>
		{/each}
	</div>

	<div class="card-subtle row-wrap" style="justify-content: space-between;">
		<span>Want the complete feature-by-feature Android &amp; iOS matrix?</span>
		<a
			href={githubBlobUrl(data.siteConfig.githubRepoUrl, 'ROADMAP.md')}
			target="_blank"
			rel="noopener noreferrer"
			class="btn btn-sm btn-secondary"
		>
			View ROADMAP.md on GitHub ↗
		</a>
	</div>
</section>

<style>
	.clean-list {
		margin: 0;
		padding-left: 1.2rem;
		display: flex;
		flex-direction: column;
		gap: 0.42rem;
		color: var(--text-muted);
		font-size: 0.93rem;
	}
</style>
