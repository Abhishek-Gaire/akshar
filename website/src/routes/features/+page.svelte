<!--
  Copyright (C) 2026 The Akshar Contributors
  Licensed under the Apache License, Version 2.0
-->
<script lang="ts">
	import NepaliLayoutComparison from '$lib/components/NepaliLayoutComparison.svelte';
	import NepaliUnicodePhoneticPreview from '$lib/components/NepaliUnicodePhoneticPreview.svelte';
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
			badge: 'Community Requested',
			title: 'Direct Nepali Unicode Phonetic (युनिकोड ध्वन्यात्मक)',
			desc: 'MPP Nepali Unicode Romanized mobile 11-11-8 grid (nepali_unicode_phonetic) with 30 Normal + 30 Shift direct Devanagari keys mapped phonetically to QWERTY - emitting pure NFC Unicode with zero U+25CC.'
		},
		{
			badge: 'Beginner Friendly',
			title: 'Direct Nepali Alphabet & English QWERTY',
			desc: 'Intuitive Direct Devanagari Alphabet layout for new typists alongside fast English US QWERTY, one-tap globe switching, and dedicated Nepali (०-९) / English (0-9) numeral & symbol pads.'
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
			title: 'Bikram Sambat & Preeti <-> Unicode Tools',
			desc: 'Built-in Bikram Sambat (वि.सं.) calendar/date insertion utilities, Nepali formal greeting & administrative snippets, and dedicated Preeti <-> Unicode text conversion tools in the shared core.'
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
			capability: 'Bakaman, Preeti mode, Romanized, Unicode Phonetic, Alphabet, English US',
			offline: '100% Included Offline',
			full: '100% Included Offline'
		},
		{
			capability: 'Devanagari Composition, Predictions, Autocorrect, Personal Dictionary',
			offline: '100% Included Offline',
			full: '100% Included Offline'
		},
		{
			capability: 'Bikram Sambat, Preeti <-> Unicode, Clipboard Privacy, Snygg Themes',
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
		<span class="eyebrow">
			{pickText(prefs.locale, 'Capabilities, Layouts & Editions', 'सुविधा, लेआउट र संस्करणहरू')}
		</span>
		<h1>
			{pickText(prefs.locale, 'Designed for real Nepali typing', 'वास्तविक नेपाली टाइपिङका लागि निर्मित')}
		</h1>
		<p class="lead">
			{pickText(
				prefs.locale,
				'From Traditional Bakaman and Preeti journalists to Direct Unicode Phonetic and smart bilingual Romanized Nepali messaging, Akshar treats Devanagari as a first-class script - not an afterthought.',
				'परम्परागत बकमान र प्रीति प्रयोगकर्तादेखि प्रत्यक्ष युनिकोड ध्वन्यात्मक र स्मार्ट रोमनाइज्ड नेपाली सन्देशसम्म, अक्षरले देवनागरीलाई प्रथम श्रेणीको लिपिका रूपमा निर्माण गरेको छ।'
			)}
		</p>
	</div>
</section>

<section class="container stack-lg">
	<NepaliLayoutComparison showTryLinks={true} />

	<div id="unicode-phonetic-preview" class="stack-md">
		<NepaliUnicodePhoneticPreview showPlaygroundLink={true} />
	</div>

	<div class="stack-md">
		<div>
			<h2>{pickText(prefs.locale, 'Core Capabilities', 'मुख्य क्षमताहरू')}</h2>
			<p>
				{pickText(
					prefs.locale,
					'Every layout shares Akshar offline Devanagari composition, deletion, and privacy guarantees.',
					'हरेक लेआउटले अक्षरको अफलाइन देवनागरी संयोजन, मेटाउने प्रणाली र गोपनीयता सुरक्षा साझा गर्छन्।'
				)}
			</p>
		</div>

		<div class="grid-3">
			{#each featureCards as card (card.title)}
				<article class="card stack-sm">
					<span class="badge badge-crimson" style="align-self: flex-start;">{card.badge}</span>
					<h3>{card.title}</h3>
					<p style="margin: 0; font-size: 0.93rem;">{card.desc}</p>
				</article>
			{/each}
		</div>
	</div>

	<div class="stack-md">
		<div>
			<h2>
				{pickText(
					prefs.locale,
					'Strict Offline Edition vs. Full Edition',
					'पूर्ण अफलाइन संस्करण र पूर्ण संस्करणको तुलना'
				)}
			</h2>
			<p>
				{pickText(
					prefs.locale,
					'Two Android builds from one open-source codebase - so privacy-first users get an OS-enforced zero-network guarantee while mainstream users can opt into voice or handwriting tools.',
					'एउटै खुला-स्रोत कोडबेसबाट दुई एन्ड्रोइड बिल्ड - ताकि गोपनीयता-प्रथम प्रयोगकर्ताले शून्य इन्टरनेट अनुमतिको सुनिश्चितता पाउन सकून्।'
				)}
			</p>
		</div>

		<div class="table-wrap">
			<table>
				<thead>
					<tr>
						<th>{pickText(prefs.locale, 'Capability', 'सुविधा')}</th>
						<th>{pickText(prefs.locale, 'Strict Offline Edition', 'पूर्ण अफलाइन संस्करण')}</th>
						<th>{pickText(prefs.locale, 'Full Edition', 'पूर्ण संस्करण')}</th>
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
		<a href="/download" class="btn btn-primary">
			{pickText(prefs.locale, 'Download Alpha APKs', 'अल्फा APK डाउनलोड गर्नुहोस्')}
		</a>
		<a href="/playground" class="btn btn-secondary">
			{pickText(prefs.locale, 'Open Interactive Playground', 'प्रत्यक्ष प्रयोगशाला खोल्नुहोस्')}
		</a>
		<a href="/privacy" class="btn btn-ghost">
			{pickText(prefs.locale, 'Read Privacy Guarantees', 'गोपनीयता प्रतिबद्धता पढ्नुहोस्')}
		</a>
	</div>
</section>
