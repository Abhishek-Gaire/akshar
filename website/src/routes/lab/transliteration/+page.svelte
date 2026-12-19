<script lang="ts">
	import { page } from '$app/state';
	import type { PageData } from './$types';
	import TurnstileWidget from '$lib/components/TurnstileWidget.svelte';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();

	let romanizedInput = $state(page.url.searchParams.get('roman') ?? '');
	let devanagariText = $state(page.url.searchParams.get('suggested') ?? '');
	let alternativeSpellings = $state('');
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
					kind: 'transliteration',
					romanizedInput,
					devanagariText,
					alternativeSpellings,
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
				errors = payload.errors ?? ['Unable to submit contribution. Please review your inputs.'];
			} else {
				successId = payload.contribution?.id ?? 'submitted';
				romanizedInput = '';
				devanagariText = '';
				alternativeSpellings = '';
				contextNote = '';
				cc0Consent = false;
			}
		} catch {
			errors = ['Network error while submitting contribution. Please try again.'];
		} finally {
			submitting = false;
			turnstileResetKey += 1;
		}
	}
</script>

<svelte:head>
	<title>Submit Transliteration · Akshar Lab</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Akshar Lab · Transliteration Mapping</span>
		<h1>Contribute Romanized → Nepali Pair</h1>
		<p class="lead">
			Help Akshar learn natural Nepali chat spellings and regional variants (for example,
			<code>chha</code> / <code>cha</code> / <code>xa</code> → <span class="deva">छ</span>).
		</p>
	</div>
</section>

<section class="container" style="max-width: 780px;">
	<form class="card stack-md" onsubmit={handleSubmit}>
		{#if successId}
			<div class="callout callout-forest" role="status">
				<strong>Thank you!</strong> Your transliteration entry (<code>{successId}</code>) entered
				the <strong>pending</strong> verification queue.
				<a href="/lab/verify">Review pending submissions →</a>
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
				<label for="tr-roman">Primary Romanized Input *</label>
				<input
					id="tr-roman"
					type="text"
					bind:value={romanizedInput}
					placeholder="e.g. chha, hunchha, kathmandu"
					required
					maxlength="80"
				/>
				<span class="form-hint">Latin spelling as typed on a QWERTY keyboard.</span>
			</div>

			<div class="form-field">
				<label for="tr-deva">Nepali Devanagari Equivalent *</label>
				<input
					id="tr-deva"
					type="text"
					class="deva"
					bind:value={devanagariText}
					placeholder="e.g. छ, हुन्छ, काठमाडौँ"
					required
					maxlength="120"
				/>
				<span class="form-hint">Normalized automatically to NFC Unicode Devanagari.</span>
			</div>
		</div>

		<div class="form-field">
			<label for="tr-alts">Alternative Romanized Spellings (Optional)</label>
			<input
				id="tr-alts"
				type="text"
				bind:value={alternativeSpellings}
				placeholder="e.g. cha, xa"
			/>
			<span class="form-hint">Comma-separated informal or chat variants (up to 12).</span>
		</div>

		<div class="form-field">
			<label for="tr-note">Context / Pronunciation Note (Optional)</label>
			<textarea
				id="tr-note"
				rows="3"
				bind:value={contextNote}
				placeholder="Explain usage context, dialect, or why this spelling matters (no personal info)."
				maxlength="400"
			></textarea>
		</div>

		<div class="grid-2">
			<div class="form-field">
				<label for="tr-handle">Contributor Handle (Optional)</label>
				<input
					id="tr-handle"
					type="text"
					bind:value={contributorHandle}
					disabled={isAnonymous}
					placeholder="e.g. your-github-handle"
					maxlength="39"
				/>
				<span class="form-hint">Shown on the verified contributor leaderboard if provided.</span>
			</div>

			<div class="form-field" style="justify-content: flex-end;">
				<label class="checkbox-row">
					<input type="checkbox" bind:checked={isAnonymous} />
					<span>Submit anonymously (do not attach a public handle)</span>
				</label>
			</div>
		</div>

		<label class="checkbox-row">
			<input type="checkbox" bind:checked={cc0Consent} required />
			<span>
				<strong>CC0-1.0 Public Domain Consent (Required):</strong> I confirm this linguistic entry
				contains no personal or private data, is my original or public linguistic knowledge, and I
				voluntarily dedicate it under <strong>CC0-1.0</strong> for public inclusion in Akshar Corpus
				and Akshar Engine.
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
				{submitting ? 'Submitting…' : 'Submit Transliteration Pair'}
			</button>
		</div>
	</form>
</section>
