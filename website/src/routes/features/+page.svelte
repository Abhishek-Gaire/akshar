<script lang="ts">
	import { pickText } from '$lib/i18n';
	import { usePreferences } from '$lib/preferences.svelte';

	const prefs = usePreferences();

	const featureCards = [
		{
			badge: 'Layouts',
			title: 'Traditional Nepali Bakaman (बकमान)',
			desc: 'Faithful 4-row touch layout and 47-key hardware keyboard mapper aligned with the MPP/LTK Traditional Nepali specification, complete with Danda modifier bar and long-press conjunct popups.'
		},
		{
			badge: 'Legacy Muscle Memory',
			title: 'Preeti-Style Half-Consonant Mode',
			desc: 'Dedicated Preeti half-consonant shift variant (nepali_bakaman_preeti) plus optional visual-order pre-base इ-कार (ि) reordering - while always emitting 100% clean, standard Unicode Devanagari.'
		},
		{
			badge: 'Phonetic AI-Free Local Engine',
			title: 'Smart Romanized Nepali',
			desc: 'Hybrid phonetic syllable lattice + lexicon handling informal Nepali chat spellings (chha/cha/xa, hunchha/hunxa, ramro/raamro), English code-switching preservation, and URL/email/@handle bypass.'
		},
		{
			badge: 'Beginner Friendly',
			title: 'Direct Nepali Alphabet & English QWERTY',
			desc: 'Intuitive Direct Devanagari Alphabet layout for new typists alongside fast English QWERTY, one-tap globe switching, and dedicated Nepali (०–९) / English (0–9) numeral & symbol pads.'
		},
		{
			badge: 'Devanagari Engineering',
			title: 'Unicode Composition & Akshara-Safe Editing',
			desc: 'NFC canonicalization, accidental double-virama protection, code-point-step Devanagari deletion (backspace strips matras cleanly without wiping whole syllables), and akshara-aware cursor editing.'
		},
		{
			badge: 'Linguistic Intelligence',
			title: 'Offline Word Predictions & Conservative Autocorrect',
			desc: 'Context-aware Nepali bigram suggestions and confidence-gated autocorrection that never aggressively replaces valid Nepali words. Bakaman stays suggestions-only by default.'
		},
		{
			badge: 'Nepali Utilities',
			title: 'Bikram Sambat & Preeti ↔ Unicode Tools',
			desc: 'Built-in Bikram Sambat (वि.सं.) calendar/date insertion utilities, Nepali formal greeting & administrative snippets, and dedicated Preeti ↔ Unicode text conversion tools in the shared core.'
		},
		{
			badge: 'Privacy Hardening',
			title: 'Clipboard Privacy & Sensitive-Field Protection',
			desc: 'Respects Android EXTRA_IS_SENSITIVE, password/PIN input types, IME_FLAG_NO_PERSONALIZED_LEARNING, and Incognito mode - suppressing learning and sensitive capture.'
		},
		{
			badge: 'Full Edition (Optional)',
			title: 'Voice Typing & Handwriting Recognition',
			desc: 'Voice typing (ne-NP & en via system SpeechRecognizer) is isolated to Full Edition and runs only on explicit mic tap. Offline handwriting canvas and optional digital ink remain strictly opt-in.'
		}
	];

	const editionRows = [
		{
			capability: 'android.permission.INTERNET',
			offline: 'Absent (CI-verified)',
			full: 'Declared for optional connected tools'
		},
		{
			capability: 'Traditional Bakaman, Preeti mode, Romanized, Alphabet, QWERTY',
			offline: '100% Included Offline',
			full: '100% Included Offline'
		},
		{
			capability: 'Devanagari Composition, Predictions, Autocorrect, Personal Dictionary',
			offline: '100% Included Offline',
			full: '100% Included Offline'
		},
		{
			capability: 'Bikram Sambat, Preeti ↔ Unicode, Clipboard Privacy, Snygg Themes',
			offline: '100% Included Offline',
			full: '100% Included Offline'
		},
		{
			capability: 'Offline Handwriting Canvas',
			offline: 'Open / on-device only (zero proprietary SDK)',
			full: 'Included + optional on-device digital ink model download'
		},
		{
			capability: 'Voice Typing (ne-NP / en via Android SpeechRecognizer)',
			offline: 'Not bundled (strict zero-network guarantee)',
			full: 'Optional, user-tap only, disabled by default'
		},
		{
			capability: 'Proprietary SDKs / Ads / Trackers / Silent Telemetry',
			offline: 'Zero (strictly forbidden)',
			full: 'Zero ads · Zero trackers · Zero keystroke telemetry'
		},
		{
			capability: 'Distribution Target',
			offline: 'GitHub Releases · F-Droid aligned',
			full: 'GitHub Releases · Direct APK · Play Store (planned)'
		}
	];
</script>

<svelte:head>
	<title>Features · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Capabilities &amp; Editions</span>
		<h1>{pickText(prefs.locale, 'Designed for real Nepali typing', 'वास्तविक नेपाली टाइपिङका लागि निर्मित')}</h1>
		<p class="lead">
			From professional Bakaman and Preeti journalists to everyday bilingual Romanized Nepali
			messaging, Akshar treats Devanagari as a first-class script - not an afterthought.
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="grid-3">
		{#each featureCards as card (card.title)}
			<article class="card stack-sm">
				<span class="badge badge-crimson" style="align-self: flex-start;">{card.badge}</span>
				<h3>{card.title}</h3>
				<p style="margin: 0; font-size: 0.93rem;">{card.desc}</p>
			</article>
		{/each}
	</div>

	<div class="stack-md">
		<div>
			<h2>Strict Offline Edition vs. Full Edition</h2>
			<p>
				Two Android builds from one open-source codebase - so privacy-first users get an OS-enforced
				zero-network guarantee while mainstream users can opt into voice or handwriting tools.
			</p>
		</div>

		<div class="table-wrap">
			<table>
				<thead>
					<tr>
						<th>Capability</th>
						<th>Strict Offline Edition</th>
						<th>Full Edition</th>
					</tr>
				</thead>
				<tbody>
					{#each editionRows as row (row.capability)}
						<tr>
							<td><strong>{row.capability}</strong></td>
							<td>{row.offline}</td>
							<td>{row.full}</td>
						</tr>
					{/each}
				</tbody>
			</table>
		</div>
	</div>

	<div class="row-wrap">
		<a href="/download" class="btn btn-primary">Download Alpha APKs</a>
		<a href="/playground" class="btn btn-secondary">Try Romanized Playground</a>
		<a href="/privacy" class="btn btn-ghost">Read Privacy Guarantees</a>
	</div>
</section>
