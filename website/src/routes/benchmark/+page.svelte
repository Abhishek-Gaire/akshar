<script lang="ts">
	import type { PageData } from './$types';
	import { CURRENT_RELEASE_TAG, githubBlobUrl, githubTreeUrl } from '$lib/releases';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();

	const ciSnapshot = [
		{
			label: 'AKD1 v1 CI JVM Engine Heap',
			value: '10.12 MB',
			note: 'Down 69.1% from 32.71 MB pre-AKD1 (CI JVM measurement)'
		},
		{
			label: 'AKD1 v1 Engine Cold Start',
			value: '604 ms',
			note: 'Measured in automated CI JVM benchmark run'
		},
		{
			label: 'Seed False Autocorrect Rate',
			value: '0.00%',
			note: '20.5x faster local Devanagari autocorrect p50 on seed suite'
		},
		{
			label: 'Seed Evaluation Suite',
			value: '215 items',
			note: 'Provisional 0.1.0-seed - actively expanding toward 5,000'
		}
	];

	const metrics = [
		{
			metric: 'Engine Memory & Cold Start (AKD1 v1)',
			desc: 'Compact binary lexicon footprint and startup time in :core:nepali-linguistics.',
			status: `Measured in CI (${CURRENT_RELEASE_TAG}): 10.12 MB JVM heap, 604 ms cold start · Android device profiling pending`
		},
		{
			metric: 'Top-1 / Top-3 Romanized Transliteration',
			desc: 'Exact NFC Devanagari match on human-verified Romanized Nepali words, chat variants (chha/cha/xa, hunxa), and 30 multi-word sentences.',
			status: 'CI active on 215-item seed suite (expanding) · Comparative device runs NOT_MEASURED'
		},
		{
			metric: 'Code-Switching Preservation',
			desc: 'Preserving natural English words (office, meeting, phone, email) and bypassing URLs/@handles inside mixed Nepali sentences.',
			status: 'CI active on seed suite (expanding)'
		},
		{
			metric: 'Conservative Autocorrect Safety (FAR)',
			desc: 'False-positive replacement rate on valid Nepali proper nouns, cultural words, and literary forms - ensuring Bakaman & Romanized typing never silently corrupts valid Nepali.',
			status: '0.00% FAR on 215-item seed suite (20.5x faster p50 with AKD1)'
		},
		{
			metric: 'On-Device Keypress Latency & Comparative Baselines',
			desc: 'Physical-device keypress processing (<16.6 ms target), local suggestion latency (<30 ms target), and controlled black-box runs alongside Gboard and Hamro Nepali Keyboard.',
			status: 'NOT_MEASURED (physical-device testing pending)'
		}
	];
</script>

<svelte:head>
	<title>Akshar Benchmark · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Reproducible Evaluation · Zero Fabricated Scores · {CURRENT_RELEASE_TAG}</span>
		<h1>Akshar Benchmark</h1>
		<p class="lead">
			Akshar is built as a <strong>free, open-source, community-driven privacy-first Nepali
			keyboard alternative</strong>. We publish honest, reproducible measurements against
			<strong>human-verified Nepali ground truth</strong> and never claim superiority over Gboard
			or any other keyboard without reproducible hardware evidence.
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="callout callout-amber">
		<strong>Honest Positioning &amp; Dataset Maturity ({CURRENT_RELEASE_TAG}):</strong> We publish
		<strong>zero fabricated scores</strong> and make <strong>zero unverified superiority claims
		over Gboard</strong>. Automated CI runs currently verify AKD1 v1 engine heap
		(<code>10.12 MB</code> JVM), cold start (<code>604 ms</code>), and non-regression gates over our
		provisional <strong>215-item seed suite</strong> (<code>0.1.0-seed</code>: 120 Romanized words,
		30 sentences, 40 spelling/FAR items, 25 Unicode composition checks). The benchmark suite is
		<strong>actively expanding beyond the 215-item seed</strong>, while physical-device latency and
		comparative tests against Gboard and Hamro Nepali Keyboard remain explicitly marked
		<strong>NOT_MEASURED</strong> until community hardware runs are published.
	</div>

	<div class="stack-md">
		<div class="row-wrap" style="justify-content: space-between;">
			<h2 style="margin: 0;">Current CI Snapshot ({CURRENT_RELEASE_TAG} · AKD1 v1)</h2>
			<span class="badge badge-forest">Measured in CI JVM · Not Physical Android Device</span>
		</div>
		<div class="grid-4">
			{#each ciSnapshot as stat (stat.label)}
				<div class="card stack-sm">
					<div class="stat-value">{stat.value}</div>
					<strong style="font-size: 0.9rem;">{stat.label}</strong>
					<span class="form-hint">{stat.note}</span>
				</div>
			{/each}
		</div>
	</div>

	<div class="stack-md">
		<h2>Evaluation Dimensions &amp; Measurement Status</h2>
		<div class="table-wrap">
			<table>
				<thead>
					<tr>
						<th>Dimension</th>
						<th>What It Measures</th>
						<th>Current Status ({CURRENT_RELEASE_TAG})</th>
					</tr>
				</thead>
				<tbody>
					{#each metrics as m (m.metric)}
						<tr>
							<td><strong>{m.metric}</strong></td>
							<td>{m.desc}</td>
							<td><span class="badge" style="white-space: normal;">{m.status}</span></td>
						</tr>
					{/each}
				</tbody>
			</table>
		</div>
	</div>

	<div class="grid-2">
		<div class="card stack-sm">
			<h3>Honest Evaluation &amp; Comparison Methodology</h3>
			<ul class="clean-list">
				<li><strong>Free, Open-Source Alternative First:</strong> Akshar exists to give Nepali speakers an auditable, offline, zero-tracker keyboard choice - not to chase marketing claims without evidence.</li>
				<li><strong>Human-Verified Ground Truth:</strong> Every evaluation word and sentence is verified by native Nepali speakers in canonical NFC Devanagari - never synthetic distillation from any proprietary keyboard.</li>
				<li><strong>Expanding Beyond the 215-Item Seed:</strong> The current <code>0.1.0-seed</code> suite is transparently labeled provisional (4.3% of our 5,000-example target) and is actively growing through peer-reviewed CC0-1.0 sentences.</li>
				<li><strong>Strict Offline vs. Online Separation:</strong> Any future physical-device comparison against Gboard or other keyboards must record Offline Mode (Airplane Mode ON) and Online Mode separately, with exact versions and device specs.</li>
				<li><strong>Zero Unauthorized Scraping:</strong> Comparative testing is performed manually on user-owned devices - never via reverse-engineering or unauthorized API extraction.</li>
			</ul>
		</div>

		<div class="card stack-sm">
			<h3>Explore Benchmark Artifacts</h3>
			<p>
				Inspect the held-out seed datasets, leakage checker, CI benchmark reports, and reproducible
				evaluation scripts directly in the repository:
			</p>
			<div class="stack-sm">
				<a
					href={githubTreeUrl(data.siteConfig.githubRepoUrl, 'benchmarks')}
					target="_blank"
					rel="noopener noreferrer"
					class="btn btn-primary"
				>
					Open benchmarks/ Directory ↗
				</a>
				<a
					href={githubBlobUrl(data.siteConfig.githubRepoUrl, 'docs/BENCHMARK_METHODOLOGY.md')}
					target="_blank"
					rel="noopener noreferrer"
					class="btn btn-secondary"
				>
					Read BENCHMARK_METHODOLOGY.md ↗
				</a>
				<a href="/lab/sentences" class="btn btn-ghost">
					Contribute CC0 Evaluation Sentences ->
				</a>
			</div>
		</div>
	</div>
</section>

<style>
	.clean-list {
		margin: 0;
		padding-left: 1.2rem;
		display: flex;
		flex-direction: column;
		gap: 0.48rem;
		color: var(--text-muted);
		font-size: 0.92rem;
	}
</style>
