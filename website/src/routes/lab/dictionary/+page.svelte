<script lang="ts">
	import type { PageData } from './$types';
	import TurnstileWidget from '$lib/components/TurnstileWidget.svelte';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();

	let devanagariText = $state('');
	let romanizedInput = $state('');
	let alternativeSpellings = $state('');
	let meaningPos = $state('');
	let usageExample = $state('');
	let contextNote = $state('');
	let contributorHandle = $state('');
	let isAnonymous = $state(false);
	let cc0Consent = $state(false);
	let turnstileToken = $state('');
	let turnstileResetKey = $state(0);

	let submitting = $state(false);
	let errors = $state<string[]>([]);
	let successId = $state<string | null>(null);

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
					kind: 'dictionary',
					devanagariText,
					romanizedInput: romanizedInput || null,
					alternativeSpellings,
					meaningPos,
					usageExample,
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
				errors = payload.errors ?? ['Unable to submit dictionary entry.'];
			} else {
				successId = payload.contribution?.id ?? 'submitted';
				devanagariText = '';
				romanizedInput = '';
				alternativeSpellings = '';
				meaningPos = '';
				usageExample = '';
				contextNote = '';
				cc0Consent = false;
			}
		} catch {
			errors = ['Network error while submitting dictionary word.'];
		} finally {
			submitting = false;
			turnstileResetKey += 1;
		}
	}
</script>

<svelte:head>
	<title>Submit Dictionary Word · Akshar Lab</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Akshar Lab · Nepali Dictionary</span>
		<h1>Contribute a Nepali Word</h1>
		<p class="lead">
			Expand Akshar’s open Nepali vocabulary with standard words, regional terms, modern compound
			nouns, or spelling corrections - complete with meaning and usage example.
		</p>
	</div>
</section>

<section class="container" style="max-width: 780px;">
	<form class="card stack-md" onsubmit={handleSubmit}>
		{#if successId}
			<div class="callout callout-forest" role="status">
				<strong>Dictionary entry recorded!</strong> ID: <code>{successId}</code> (status:
				<strong>pending</strong>). <a href="/lab/verify">View in verification queue →</a>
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

		<div class="grid-2">
			<div class="form-field">
				<label for="dict-word">Nepali Word (Devanagari) *</label>
				<input
					id="dict-word"
					type="text"
					class="deva"
					bind:value={devanagariText}
					placeholder="e.g. सजिलो, भन्ज्याङ, अक्षर"
					required
					maxlength="80"
				/>
			</div>

			<div class="form-field">
				<label for="dict-roman">Common Romanization (Optional)</label>
				<input
					id="dict-roman"
					type="text"
					bind:value={romanizedInput}
					placeholder="e.g. sajilo, bhanjyang"
					maxlength="80"
				/>
			</div>
		</div>

		<div class="form-field">
			<label for="dict-alts">Alternative Spellings (Optional)</label>
			<input
				id="dict-alts"
				type="text"
				class="deva"
				bind:value={alternativeSpellings}
				placeholder="e.g. काठमाडौँ, काठमाडौं"
			/>
			<span class="form-hint">Comma-separated accepted Devanagari or Romanized variants.</span>
		</div>

		<div class="form-field">
			<label for="dict-meaning">Meaning &amp; Part of Speech (Optional)</label>
			<input
				id="dict-meaning"
				type="text"
				bind:value={meaningPos}
				placeholder="e.g. noun - mountain pass / ridge; adjective - easy, convenient"
				maxlength="240"
			/>
		</div>

		<div class="form-field">
			<label for="dict-example">Usage Example Sentence (Optional)</label>
			<textarea
				id="dict-example"
				rows="2"
				class="deva"
				bind:value={usageExample}
				placeholder="e.g. यो किबोर्ड चलाउन धेरै सजिलो छ।"
				maxlength="320"
			></textarea>
		</div>

		<div class="form-field">
			<label for="dict-note">Correction / Editorial Note (Optional)</label>
			<textarea
				id="dict-note"
				rows="2"
				bind:value={contextNote}
				placeholder="Note if correcting an existing spelling, hraswa/dirgha rule, or regional usage."
				maxlength="400"
			></textarea>
		</div>

		<div class="grid-2">
			<div class="form-field">
				<label for="dict-handle">Contributor Handle (Optional)</label>
				<input
					id="dict-handle"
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
				<strong>CC0-1.0 Public Domain Consent (Required):</strong> I confirm this entry contains no
				personal data or copyrighted dictionary excerpts and dedicate it under <strong>CC0-1.0</strong>
				for public inclusion in Akshar Corpus.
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
				{submitting ? 'Submitting…' : 'Submit Dictionary Word'}
			</button>
		</div>
	</form>
</section>
