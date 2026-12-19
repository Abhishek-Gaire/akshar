<script lang="ts">
	import type { PageData } from './$types';
	import type { SentenceTag } from '$lib/server/types';
	import TurnstileWidget from '$lib/components/TurnstileWidget.svelte';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();

	let romanizedInput = $state('');
	let devanagariText = $state('');
	let sentenceTag = $state<SentenceTag>('colloquial');
	let contextNote = $state('');
	let contributorHandle = $state('');
	let isAnonymous = $state(false);
	let cc0Consent = $state(false);
	let turnstileToken = $state('');
	let turnstileResetKey = $state(0);

	let submitting = $state(false);
	let errors = $state<string[]>([]);
	let successId = $state<string | null>(null);

	const tagOptions: Array<{ value: SentenceTag; label: string }> = [
		{ value: 'standard', label: 'Standard Nepali (मानक नेपाली)' },
		{ value: 'colloquial', label: 'Colloquial / Everyday Chat (बोलिचाली)' },
		{ value: 'mixed-nepali-english', label: 'Mixed Nepali–English Code-Switching' },
		{ value: 'regional', label: 'Regional / Local Dialect (क्षेत्रीय)' },
		{ value: 'literary', label: 'Literary / Formal (साहित्यिक / औपचारिक)' }
	];

	async function handleSubmit(event: SubmitEvent) {
		event.preventDefault();
		errors = [];
		successId = null;
		submitting = true;

		try {
			const res = await fetch('/api/contributions', {
				method: 'POST',
				headers: { 'Content-Type': 'application/json' },
				body: JSON.stringify({
					kind: 'sentence',
					romanizedInput,
					devanagariText,
					sentenceTag,
					contextNote,
					contributorHandle: isAnonymous ? null : contributorHandle,
					isAnonymous,
					cc0Consent,
					turnstileToken
				})
			});

			const payload = (await res.json()) as {
				ok: boolean;
				errors?: string[];
				contribution?: { id: string };
			};

			if (!res.ok || !payload.ok) {
				errors = payload.errors ?? ['Unable to submit sentence pair.'];
			} else {
				successId = payload.contribution?.id ?? 'submitted';
				romanizedInput = '';
				devanagariText = '';
				contextNote = '';
				cc0Consent = false;
			}
		} catch {
			errors = ['Network error while submitting sentence pair.'];
		} finally {
			submitting = false;
			turnstileResetKey += 1;
		}
	}
</script>

<svelte:head>
	<title>Submit Nepali Sentence · Akshar Lab</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Akshar Lab · Parallel Sentences</span>
		<h1>Contribute a Natural Nepali Sentence</h1>
		<p class="lead">
			Parallel Romanized + Devanagari sentences power bigram context predictions, mixed
			Nepali–English code-switching, and honest Akshar Benchmark evaluation suites.
		</p>
	</div>
</section>

<section class="container" style="max-width: 780px;">
	<form class="card stack-md" onsubmit={handleSubmit}>
		{#if successId}
			<div class="callout callout-forest" role="status">
				<strong>Sentence submitted!</strong> ID: <code>{successId}</code> (status:
				<strong>pending</strong>). <a href="/lab/verify">Help verify pending entries →</a>
			</div>
		{/if}

		{#if errors.length > 0}
			<div class="callout callout-crimson" role="alert">
				<strong>Submission blocked:</strong>
				<ul style="margin: 0.4rem 0 0; padding-left: 1.2rem;">
					{#each errors as err (err)}
						<li>{err}</li>
					{/each}
				</ul>
			</div>
		{/if}

		<div class="form-field">
			<label for="sent-roman">Natural Romanized Sentence *</label>
			<textarea
				id="sent-roman"
				rows="3"
				bind:value={romanizedInput}
				placeholder="e.g. aaja office jaana ali dhila hunchha"
				required
				maxlength="400"
			></textarea>
			<span class="form-hint">Write how Nepali speakers naturally type in Romanized Latin.</span>
		</div>

		<div class="form-field">
			<label for="sent-deva">Nepali Devanagari Equivalent *</label>
			<textarea
				id="sent-deva"
				rows="3"
				class="deva"
				bind:value={devanagariText}
				placeholder="e.g. आज office जान अलि ढिला हुन्छ"
				required
				maxlength="500"
			></textarea>
			<span class="form-hint">For mixed Nepali–English sentences, keep naturally English words in Latin.</span>
		</div>

		<div class="form-field">
			<label for="sent-tag">Style / Domain Tag *</label>
			<select id="sent-tag" bind:value={sentenceTag}>
				{#each tagOptions as opt (opt.value)}
					<option value={opt.value}>{opt.label}</option>
				{/each}
			</select>
		</div>

		<div class="form-field">
			<label for="sent-note">Context Note (Optional)</label>
			<input
				id="sent-note"
				type="text"
				bind:value={contextNote}
				placeholder="Optional domain note (synthetic/generic examples only — never private chats)."
				maxlength="400"
			/>
		</div>

		<div class="grid-2">
			<div class="form-field">
				<label for="sent-handle">Contributor Handle (Optional)</label>
				<input
					id="sent-handle"
					type="text"
					bind:value={contributorHandle}
					disabled={isAnonymous}
					placeholder="e.g. your-github-handle"
					maxlength="39"
				/>
			</div>
			<div class="form-field" style="justify-content: flex-end;">
				<label class="checkbox-row">
					<input type="checkbox" bind:checked={isAnonymous} />
					<span>Submit anonymously</span>
				</label>
			</div>
		</div>

		<label class="checkbox-row">
			<input type="checkbox" bind:checked={cc0Consent} required />
			<span>
				<strong>CC0-1.0 Public Domain Consent (Required):</strong> I confirm this sentence is
				original/synthetic, contains zero private messages or PII, and I voluntarily dedicate it
				under <strong>CC0-1.0</strong> for Akshar Corpus &amp; Akshar Benchmark.
			</span>
		</label>

		<TurnstileWidget
			siteKey={data.siteConfig.turnstileSiteKey}
			onToken={(token) => (turnstileToken = token)}
			resetKey={turnstileResetKey}
		/>

		<div class="row-wrap" style="justify-content: space-between;">
			<a href="/lab" class="btn btn-ghost">← Back to Lab</a>
			<button type="submit" class="btn btn-primary" disabled={submitting}>
				{submitting ? 'Submitting…' : 'Submit Sentence Pair'}
			</button>
		</div>
	</form>
</section>
