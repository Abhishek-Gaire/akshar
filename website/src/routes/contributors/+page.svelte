<script lang="ts">
	import type { PageData } from './$types';
	import { githubBlobUrl } from '$lib/releases';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();
</script>

<svelte:head>
	<title>Contributors &amp; AI Policy · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Community &amp; Attribution</span>
		<h1>Contributors</h1>
		<p class="lead">
			Akshar stands on the shoulders of open-source keyboard engineers, Nepali linguists, Bakaman
			typists, and community reviewers who verify every word and mapping.
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="grid-2">
		<article class="card stack-sm">
			<span class="badge badge-crimson" style="align-self: flex-start;">Upstream Foundation</span>
			<h2>FlorisBoard Contributors</h2>
			<p>
				<strong>Akshar preserves FlorisBoard’s original Git history</strong>, copyright notices,
				and Apache License 2.0 attribution starting from upstream baseline commit
				<code>2a44855c</code>. We are deeply grateful to Patrick Goldinger and every upstream
				FlorisBoard contributor whose engineering made Akshar’s Android keyboard base possible.
			</p>
			<p style="margin-bottom: 0;">
				Akshar is independently maintained and is not affiliated with, sponsored by, or endorsed by
				the FlorisBoard project.
			</p>
		</article>

		<article class="card stack-sm">
			<span class="badge badge-forest" style="align-self: flex-start;">Transparent Engineering</span>
			<h2>AI-Assisted Development Statement</h2>
			<blockquote class="policy-quote">
				“Built with AI. Maintained by humans. Open to everyone.”
			</blockquote>
			<p>
				Akshar transparently embraces responsible AI-assisted engineering while holding human
				maintainers 100% accountable for code correctness, security, privacy, licensing compliance,
				and Nepali linguistic review. Out of respect for FlorisBoard’s independent human-only
				policy, AI-assisted work from Akshar is never submitted upstream to
				<code>florisboard/florisboard</code>.
			</p>
			<div>
				<a
					href={githubBlobUrl(data.siteConfig.githubRepoUrl, 'AI_POLICY.md')}
					target="_blank"
					rel="noopener noreferrer"
					class="btn btn-sm btn-secondary"
				>
					Read AI_POLICY.md ↗
				</a>
			</div>
		</article>
	</div>

	<div class="stack-md">
		<div class="row-wrap" style="justify-content: space-between;">
			<div>
				<h2 style="margin: 0;">Verified Akshar Lab Contributor Leaderboard</h2>
				<p style="margin: 0.25rem 0 0;">
					Counts reflect verified, non-anonymous CC0-1.0 contributions recorded in Akshar Lab
					(<code>{data.stats.storageMode === 'postgres' ? 'PostgreSQL' : 'In-Memory Dev Store'}</code>).
				</p>
			</div>
			<a href="/lab" class="btn btn-sm btn-primary">Contribute in Akshar Lab →</a>
		</div>

		{#if data.stats.leaderboard.length === 0}
			<div class="card">
				<p style="margin: 0;">
					No verified named contributors recorded yet in this instance. Anonymous submissions remain
					deeply valued and help grow Akshar Corpus without attaching public handles.
				</p>
			</div>
		{:else}
			<div class="table-wrap">
				<table>
					<thead>
						<tr>
							<th>Rank</th>
							<th>Handle</th>
							<th>Verified Total</th>
							<th>Transliteration</th>
							<th>Dictionary</th>
							<th>Sentences</th>
						</tr>
					</thead>
					<tbody>
						{#each data.stats.leaderboard as row, index (row.handle)}
							<tr>
								<td><strong>#{index + 1}</strong></td>
								<td><code>@{row.handle}</code></td>
								<td><strong>{row.verifiedCount}</strong></td>
								<td>{row.transliterationCount}</td>
								<td>{row.dictionaryCount}</td>
								<td>{row.sentenceCount}</td>
							</tr>
						{/each}
					</tbody>
				</table>
			</div>
		{/if}
	</div>
</section>

<style>
	.policy-quote {
		margin: 0.2rem 0 0.5rem;
		padding: 0.7rem 1rem;
		border-left: 3px solid var(--accent);
		background: var(--bg-subtle);
		border-radius: 0 var(--radius-sm) var(--radius-sm) 0;
		font-weight: 700;
		font-size: 1.02rem;
		color: var(--text);
	}
</style>
