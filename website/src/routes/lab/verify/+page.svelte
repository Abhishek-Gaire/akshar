<script lang="ts">
	import { untrack } from 'svelte';
	import type { PageData } from './$types';
	import type {
		AbuseReason,
		ContributionKind,
		ContributionRecord,
		ContributionStatus,
		VoteType
	} from '$lib/server/types';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();

	let statusFilter = $state<ContributionStatus | 'all'>(untrack(() => data.initialStatus));
	let kindFilter = $state<ContributionKind | 'all'>(untrack(() => data.initialKind));
	let items = $state<ContributionRecord[]>(untrack(() => data.items));
	let stats = $state(untrack(() => data.stats));
	let loading = $state(false);
	let feedback = $state<{ type: 'ok' | 'err'; text: string } | null>(null);

	let activeCorrectionId = $state<string | null>(null);
	let correctionText = $state('');
	let correctionComment = $state('');

	let activeReportId = $state<string | null>(null);
	let reportReason = $state<AbuseReason>('spam');
	let reportDetails = $state('');

	async function refreshQueue(
		nextStatus: ContributionStatus | 'all' = statusFilter,
		nextKind: ContributionKind | 'all' = kindFilter
	) {
		statusFilter = nextStatus;
		kindFilter = nextKind;
		loading = true;
		try {
			const res = await fetch(
				`/api/contributions?status=${encodeURIComponent(nextStatus)}&kind=${encodeURIComponent(nextKind)}`
			);
			const payload = (await res.json()) as {
				ok: boolean;
				items?: ContributionRecord[];
				stats?: typeof stats;
			};
			if (payload.ok && payload.items) {
				items = payload.items;
				if (payload.stats) stats = payload.stats;
			}
		} finally {
			loading = false;
		}
	}

	async function castVote(id: string, voteType: VoteType) {
		feedback = null;
		const body: Record<string, string | undefined> = { voteType };
		if (voteType === 'correction') {
			body.suggestedCorrection = correctionText;
			body.comment = correctionComment;
		}

		const res = await fetch(`/api/contributions/${encodeURIComponent(id)}/vote`, {
			method: 'POST',
			headers: { 'Content-Type': 'application/json' },
			body: JSON.stringify(body)
		});
		const payload = (await res.json()) as {
			ok: boolean;
			errors?: string[];
			contribution?: ContributionRecord;
		};

		if (!res.ok || !payload.ok) {
			feedback = { type: 'err', text: (payload.errors ?? ['Vote failed.']).join(' ') };
			return;
		}

		feedback = {
			type: 'ok',
			text: `Review recorded (${voteType}). Entry is now "${payload.contribution?.status}".`
		};
		activeCorrectionId = null;
		correctionText = '';
		correctionComment = '';
		await refreshQueue();
	}

	async function submitReport(id: string) {
		feedback = null;
		const res = await fetch(`/api/contributions/${encodeURIComponent(id)}/report`, {
			method: 'POST',
			headers: { 'Content-Type': 'application/json' },
			body: JSON.stringify({
				reason: reportReason,
				details: reportDetails
			})
		});
		const payload = (await res.json()) as {
			ok: boolean;
			errors?: string[];
			contribution?: ContributionRecord;
		};

		if (!res.ok || !payload.ok) {
			feedback = { type: 'err', text: (payload.errors ?? ['Report failed.']).join(' ') };
			return;
		}

		feedback = {
			type: 'ok',
			text: `Abuse report logged (${reportReason}). Status: "${payload.contribution?.status}".`
		};
		activeReportId = null;
		reportDetails = '';
		await refreshQueue();
	}

	function statusBadgeClass(status: ContributionStatus): string {
		if (status === 'verified') return 'badge-forest';
		if (status === 'disputed') return 'badge-amber';
		if (status === 'rejected') return 'badge-crimson';
		return '';
	}
</script>

<svelte:head>
	<title>Community Verification Queue · Akshar Lab</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Peer Review · Consensus Gate</span>
		<h1>Community Verification Queue</h1>
		<p class="lead">
			Entries reach <strong>verified</strong> automatically after <strong>3 independent
				confirmations</strong> with zero rejections (or via maintainer review). Conflicting votes,
			correction suggestions, or PII/abuse reports move an entry to <strong>disputed</strong>.
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="card row-wrap" style="justify-content: space-between;">
		<div class="row-wrap">
			<button
				type="button"
				class={`btn btn-sm ${statusFilter === 'pending' ? 'btn-primary' : 'btn-secondary'}`}
				onclick={() => refreshQueue('pending', kindFilter)}
			>
				Pending ({stats.pending})
			</button>
			<button
				type="button"
				class={`btn btn-sm ${statusFilter === 'verified' ? 'btn-primary' : 'btn-secondary'}`}
				onclick={() => refreshQueue('verified', kindFilter)}
			>
				Verified ({stats.verified})
			</button>
			<button
				type="button"
				class={`btn btn-sm ${statusFilter === 'disputed' ? 'btn-primary' : 'btn-secondary'}`}
				onclick={() => refreshQueue('disputed', kindFilter)}
			>
				Disputed ({stats.disputed})
			</button>
			<button
				type="button"
				class={`btn btn-sm ${statusFilter === 'rejected' ? 'btn-primary' : 'btn-secondary'}`}
				onclick={() => refreshQueue('rejected', kindFilter)}
			>
				Rejected ({stats.rejected})
			</button>
		</div>

		<div class="row-wrap">
			<label for="kind-filter" class="sr-only">Filter by type</label>
			<select
				id="kind-filter"
				value={kindFilter}
				onchange={(e) =>
					refreshQueue(statusFilter, (e.currentTarget as HTMLSelectElement).value as ContributionKind | 'all')}
				style="width: auto; padding: 0.42rem 0.7rem;"
			>
				<option value="all">All types</option>
				<option value="transliteration">Transliteration</option>
				<option value="dictionary">Dictionary</option>
				<option value="sentence">Sentences</option>
			</select>
		</div>
	</div>

	{#if feedback}
		<div
			class={`callout ${feedback.type === 'ok' ? 'callout-forest' : 'callout-crimson'}`}
			role="status"
		>
			{feedback.text}
		</div>
	{/if}

	{#if loading}
		<div class="card">Loading queue…</div>
	{:else if items.length === 0}
		<div class="card stack-sm">
			<h3>No entries in this filter</h3>
			<p style="margin: 0;">
				There are currently no <code>{statusFilter}</code> entries matching your selection. You can
				<a href="/lab/transliteration">submit a new transliteration pair</a> or switch status tabs.
			</p>
		</div>
	{:else}
		<div class="stack-md">
			{#each items as item (item.id)}
				<article class="card stack-sm">
					<div class="row-wrap" style="justify-content: space-between;">
						<div class="row-wrap">
							<span class="badge">{item.kind}</span>
							<span class={`badge ${statusBadgeClass(item.status)}`}>{item.status}</span>
							{#if item.sentenceTag}
								<span class="badge">{item.sentenceTag}</span>
							{/if}
						</div>
						<div class="row-wrap" style="font-size: 0.84rem; color: var(--text-muted);">
							<span>✓ {item.confirmCount} confirm</span>
							<span>·</span>
							<span>✕ {item.rejectCount} reject</span>
							{#if item.reportCount > 0}
								<span>·</span>
								<span style="color: var(--accent);">⚑ {item.reportCount} report</span>
							{/if}
						</div>
					</div>

					<div class="entry-main">
						{#if item.romanizedInput}
							<div class="roman-line"><code>{item.romanizedInput}</code></div>
						{/if}
						<div class="deva deva-line">{item.devanagariText}</div>
					</div>

					{#if item.alternativeSpellings.length > 0}
						<div class="form-hint">
							<strong>Alternative spellings:</strong> {item.alternativeSpellings.join(', ')}
						</div>
					{/if}
					{#if item.meaningPos}
						<div class="form-hint"><strong>Meaning / POS:</strong> {item.meaningPos}</div>
					{/if}
					{#if item.usageExample}
						<div class="form-hint deva"><strong>Example:</strong> {item.usageExample}</div>
					{/if}
					{#if item.contextNote}
						<div class="form-hint"><strong>Note:</strong> {item.contextNote}</div>
					{/if}

					<div class="row-wrap" style="justify-content: space-between; padding-top: 0.4rem;">
						<span class="form-hint">
							By {item.isAnonymous || !item.contributorHandle ? 'anonymous' : `@${item.contributorHandle}`}
							· ID <code>{item.id}</code>
						</span>

						<div class="row-wrap">
							{#if item.status !== 'rejected'}
								<button
									type="button"
									class="btn btn-sm btn-forest"
									onclick={() => castVote(item.id, 'verify')}
								>
									✓ Verify
								</button>
								<button
									type="button"
									class="btn btn-sm btn-secondary"
									onclick={() => castVote(item.id, 'reject')}
								>
									✕ Reject
								</button>
								<button
									type="button"
									class="btn btn-sm btn-ghost"
									onclick={() => {
										activeCorrectionId = activeCorrectionId === item.id ? null : item.id;
										activeReportId = null;
									}}
								>
									✎ Suggest Correction
								</button>
							{/if}
							<button
								type="button"
								class="btn btn-sm btn-ghost"
								onclick={() => {
									activeReportId = activeReportId === item.id ? null : item.id;
									activeCorrectionId = null;
								}}
							>
								⚑ Flag Abuse
							</button>
						</div>
					</div>

					{#if activeCorrectionId === item.id}
						<div class="card-subtle stack-sm">
							<div class="form-field">
								<label for={`corr-${item.id}`}>Suggested Correction *</label>
								<input
									id={`corr-${item.id}`}
									type="text"
									class="deva"
									bind:value={correctionText}
									placeholder="Enter corrected Nepali Devanagari or Romanized spelling"
								/>
							</div>
							<div class="form-field">
								<label for={`corr-note-${item.id}`}>Reason (Optional)</label>
								<input
									id={`corr-note-${item.id}`}
									type="text"
									bind:value={correctionComment}
									placeholder="Brief explanation for maintainers"
								/>
							</div>
							<div class="row-wrap">
								<button
									type="button"
									class="btn btn-sm btn-primary"
									onclick={() => castVote(item.id, 'correction')}
								>
									Submit Correction
								</button>
								<button
									type="button"
									class="btn btn-sm btn-ghost"
									onclick={() => (activeCorrectionId = null)}
								>
									Cancel
								</button>
							</div>
						</div>
					{/if}

					{#if activeReportId === item.id}
						<div class="card-subtle stack-sm">
							<div class="form-field">
								<label for={`rep-reason-${item.id}`}>Flag Reason *</label>
								<select id={`rep-reason-${item.id}`} bind:value={reportReason}>
									<option value="spam">Spam / Nonsense</option>
									<option value="pii">Contains Personal Info (PII — immediate quarantine)</option>
									<option value="abusive">Abusive / Harassment</option>
									<option value="wrong_language">Not Nepali / Wrong Language</option>
									<option value="copyright">Copyrighted Source Material</option>
									<option value="other">Other Policy Issue</option>
								</select>
							</div>
							<div class="form-field">
								<label for={`rep-details-${item.id}`}>Details (Optional)</label>
								<input
									id={`rep-details-${item.id}`}
									type="text"
									bind:value={reportDetails}
									placeholder="Briefly describe the issue"
								/>
							</div>
							<div class="row-wrap">
								<button
									type="button"
									class="btn btn-sm btn-primary"
									onclick={() => submitReport(item.id)}
								>
									Submit Abuse Flag
								</button>
								<button
									type="button"
									class="btn btn-sm btn-ghost"
									onclick={() => (activeReportId = null)}
								>
									Cancel
								</button>
							</div>
						</div>
					{/if}
				</article>
			{/each}
		</div>
	{/if}
</section>

<style>
	.entry-main {
		display: flex;
		flex-direction: column;
		gap: 0.3rem;
		padding: 0.55rem 0;
	}

	.deva-line {
		font-size: 1.4rem;
		font-weight: 700;
		color: var(--text);
	}
</style>
