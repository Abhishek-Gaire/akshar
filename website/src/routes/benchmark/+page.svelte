<script lang="ts">
	import type { PageData } from './$types';
	import { githubBlobUrl, githubTreeUrl } from '$lib/releases';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();

	const metrics = [
		{
			metric: 'Top-1 Transliteration Accuracy',
			desc: 'Exact NFC Devanagari match on human-verified Romanized Nepali words and informal chat variants (chha/cha/xa, ramro/raamro, hunchha/hunxa).',
			status: 'Automated suite active · External comparison pending'
		},
		{
			metric: 'Top-3 Recall & MRR',
			desc: 'Whether the intended Nepali word appears in the top 3 suggestion strip slots without requiring manual retyping.',
			status: 'Automated suite active'
		},
		{
			metric: 'Code-Switching Preservation',
			desc: 'Correctly preserving natural English words (office, meeting, phone, email) and bypassing URLs/@handles inside mixed Nepali sentences.',
			status: 'Automated suite active'
		},
		{
			metric: 'Conservative Autocorrect Safety',
			desc: 'False-positive replacement rate on valid Nepali words - ensuring Bakaman & Romanized typing never silently corrupts valid Nepali.',
			status: 'Automated suite active'
		},
		{
			metric: 'On-Device Latency & Memory',
			desc: 'Target <16.6 ms keypress processing and <30 ms local suggestion latency on affordable Android devices, plus <60 MB iOS Jetsam ceiling.',
			status: 'Physical-device measurement pending'
		}
	];
</script>

<svelte:head>
	<title>Akshar Benchmark · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Reproducible Evaluation · Zero Fabricated Scores</span>
		<h1>Akshar Benchmark</h1>
		<p class="lead">
			Honest, reproducible evaluation for Nepali keyboards and transliteration engines. Ground truth
			is always <strong>human-verified Nepali</strong> - never synthetic “match another proprietary
			keyboard” distillation.
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="callout callout-amber">
		<strong>Honest Reporting Pledge (Pending Comparative Measurements):</strong> We publish
		<strong>zero fabricated benchmark scores</strong>. Automated unit and linguistic regression
		suites run in CI today, while controlled physical-device comparative measurements against
		Google Gboard and Hamro Nepali Keyboard are <strong>pending manual device execution</strong> by
		community testers under documented conditions.
	</div>

	<div class="stack-md">
		<h2>Evaluation Dimensions</h2>
		<div class="table-wrap">
			<table>
				<thead>
					<tr>
						<th>Dimension</th>
						<th>What It Measures</th>
						<th>Current Measurement Status</th>
					</tr>
				</thead>
				<tbody>
					{#each metrics as m (m.metric)}
						<tr>
							<td><strong>{m.metric}</strong></td>
							<td>{m.desc}</td>
							<td><span class="badge">{m.status}</span></td>
						</tr>
					{/each}
				</tbody>
			</table>
		</div>
	</div>

	<div class="grid-2">
		<div class="card stack-sm">
			<h3>Fair Gboard Comparison Methodology</h3>
			<ul class="clean-list">
				<li><strong>Human-Verified Ground Truth:</strong> Every evaluation sentence and chat-spelling pair is verified by Nepali speakers - if another keyboard outputs a non-standard spelling, Akshar is judged against human Nepali truth, not against Gboard.</li>
				<li><strong>Clean Train/Eval Split:</strong> Held-out evaluation sets are strictly isolated from lexicon training and Akshar Lab tuning data to prevent overfitting.</li>
				<li><strong>Offline Parity Disclosure:</strong> Comparisons record whether each keyboard ran strictly offline or used cloud/server assistance, plus exact app versions and device specs.</li>
				<li><strong>Zero Unauthorized Scraping:</strong> Comparative testing is performed manually or on user-owned test devices - never via reverse-engineering or unauthorized API scraping.</li>
			</ul>
		</div>

		<div class="card stack-sm">
			<h3>Explore Benchmark Artifacts</h3>
			<p>
				Inspect our held-out evaluation sets, scoring methodology, and reproducible runner scripts
				directly in the repository:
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
					Contribute CC0 Evaluation Sentences →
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
