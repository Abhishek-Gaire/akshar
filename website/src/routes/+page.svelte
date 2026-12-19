<script lang="ts">
	import type { PageData } from './$types';
	import { COPY, pickText } from '$lib/i18n';
	import { usePreferences } from '$lib/preferences.svelte';
	import { transliterateSentence } from '$lib/engine/transliterator';
	import { CURRENT_RELEASE_TAG, releasePageUrl } from '$lib/releases';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();
	const prefs = usePreferences();
	const t = $derived(COPY[prefs.locale]);

	let previewInput = $state('aaja office jaana ali dhila hunchha');
	const previewResult = $derived(transliterateSentence(previewInput));

	const sampleChips = [
		'namaste nepal',
		'aaja office jaana ali dhila hunchha',
		'mero naam akshar ho, kasto chha?',
		'kathmandu ramro chha, bholi ghar janchhu'
	];

	const pillars = $derived([
		{
			num: '01',
			title: pickText(prefs.locale, 'Akshar Keyboard', 'अक्षर किबोर्ड'),
			href: '/features',
			badge: pickText(prefs.locale, 'Android Alpha · iOS Planned', 'एन्ड्रोइड अल्फा · iOS योजना'),
			desc: pickText(
				prefs.locale,
				'Traditional Bakaman, Preeti-style mode, smart Romanized Nepali, Direct Alphabet, and English QWERTY - built on FlorisBoard’s Apache-2.0 foundation with Strict Offline & Full editions.',
				'परम्परागत बकमान, प्रीति शैली, स्मार्ट रोमनाइज्ड नेपाली, प्रत्यक्ष वर्णमाला र अङ्ग्रेजी QWERTY - पूर्ण अफलाइन र पूर्ण संस्करणसहित।'
			)
		},
		{
			num: '02',
			title: pickText(prefs.locale, 'Akshar Engine', 'अक्षर इन्जिन'),
			href: '/developers',
			badge: 'Kotlin Multiplatform',
			desc: pickText(
				prefs.locale,
				'Shared offline KMP linguistic core (:core:nepali-linguistics) for NFC Devanagari composition, akshara-safe deletion, Bakaman mapping, phonetic transliteration, Bikram Sambat & Preeti tools.',
				'साझा अफलाइन KMP भाषिक कोर - देवनागरी संयोजन, अक्षर-सुरक्षित मेटाउने प्रणाली, बकमान म्यापिङ, रोमनाइज्ड र विक्रम संवत् उपकरण।'
			)
		},
		{
			num: '03',
			title: pickText(prefs.locale, 'Akshar Corpus', 'अक्षर भाषा कोष'),
			href: '/corpus',
			badge: 'CC0-1.0 · Audited',
			desc: pickText(
				prefs.locale,
				'Transparent, license-audited Nepali lexicons, informal Romanized chat mappings, and natural bilingual sentences - strictly separating verified open data from provisional starter sets.',
				'पारदर्शी र लाइसेन्स-प्रमाणित नेपाली शब्दकोष, च्याट रोमनाइज्ड जोडी र प्राकृतिक द्विभाषी वाक्यहरूको खुला भण्डार।'
			)
		},
		{
			num: '04',
			title: pickText(prefs.locale, 'Akshar Language Lab', 'अक्षर भाषा ल्याब'),
			href: '/lab',
			badge: pickText(prefs.locale, `${data.stats.verified} verified`, `${data.stats.verified} प्रमाणित`),
			desc: pickText(
				prefs.locale,
				'Community portal to contribute Romanized pairs, Nepali words, and sentences under CC0-1.0, backed by PII blocking, peer verification, and maintainer export gates.',
				'रोमनाइज्ड जोडी, नेपाली शब्द र वाक्य योगदान तथा सामुदायिक प्रमाणीकरण गर्ने CC0-1.0 खुला भाषा ल्याब।'
			)
		},
		{
			num: '05',
			title: pickText(prefs.locale, 'Akshar Benchmark', 'अक्षर बेन्चमार्क'),
			href: '/benchmark',
			badge: pickText(prefs.locale, 'Reproducible Eval', 'पुनरुत्पादनीय मूल्याङ्कन'),
			desc: pickText(
				prefs.locale,
				'Honest, versioned evaluation methodology measuring Nepali transliteration accuracy, code-switching preservation, and latency against human-verified Nepali ground truth.',
				'मानव-प्रमाणित नेपाली आधारमा रोमनाइज्ड शुद्धता, कोड-स्विचिङ र गति नाप्ने इमान्दार मूल्याङ्कन पद्धति।'
			)
		},
		{
			num: '06',
			title: pickText(prefs.locale, 'Akshar SDK', 'अक्षर SDK'),
			href: '/developers',
			badge: 'JVM · Android · iOS XCFramework',
			desc: pickText(
				prefs.locale,
				'Embed Akshar’s offline Nepali linguistics engine inside Android apps, JVM services, or Apple platforms under Apache-2.0 with zero cloud lock-in.',
				'Apache-2.0 अन्तर्गत एन्ड्रोइड, JVM वा iOS एपहरूमा अक्षरको अफलाइन नेपाली भाषिक इन्जिन सजिलै जडान गर्नुहोस्।'
			)
		}
	]);
</script>

<svelte:head>
	<title>Akshar (अक्षर) - {t.tagline}</title>
</svelte:head>

<section class="hero">
	<div class="container hero-grid">
		<div class="stack-md">
			<span class="eyebrow">{t.home.eyebrow}</span>
			<h1 class="deva">{t.home.heroTitle}</h1>
			<p class="hero-lead">{t.home.heroSubtitle}</p>

			<div class="row-wrap">
				<a href="/download" class="btn btn-primary">{t.home.ctaDownload}</a>
				<a href="/playground" class="btn btn-secondary">{t.home.ctaPlayground}</a>
				<a href="/lab" class="btn btn-ghost">{t.home.ctaLab}</a>
			</div>

			<div class="row-wrap trust-pills">
				<span class="badge badge-forest">Strict Offline: Zero INTERNET permission</span>
				<span class="badge">Apache-2.0 Software</span>
				<span class="badge">CC0-1.0 Community Corpus</span>
				<span class="badge badge-amber">{CURRENT_RELEASE_TAG}</span>
			</div>
		</div>

		<div class="card preview-card stack-sm">
			<div class="row-wrap" style="justify-content: space-between;">
				<h2 style="font-size: 1.12rem; margin: 0;">{t.home.previewTitle}</h2>
				<span class="badge badge-crimson">Client-side · Offline</span>
			</div>
			<p style="font-size: 0.88rem; margin: 0;">{t.home.previewSubtitle}</p>

			<label class="sr-only" for="home-mini-input">Romanized Nepali preview input</label>
			<input
				id="home-mini-input"
				type="text"
				bind:value={previewInput}
				placeholder="Type Romanized Nepali: namaste, chha, xa, ramro..."
				autocomplete="off"
				spellcheck="false"
			/>

			<div class="preview-output deva" aria-live="polite">
				{previewResult.output || 'नमस्ते नेपाल'}
			</div>

			<div class="row-wrap">
				{#each sampleChips as chip (chip)}
					<button
						type="button"
						class="chip-btn"
						onclick={() => (previewInput = chip)}
					>
						{chip}
					</button>
				{/each}
			</div>

			<div class="row-wrap" style="justify-content: space-between; padding-top: 0.35rem;">
				<span class="form-hint">Matches Akshar Engine phonetic &amp; code-switch rules</span>
				<a href="/playground" class="btn btn-sm btn-secondary">{t.home.previewOpenFull} →</a>
			</div>
		</div>
	</div>
</section>

<section class="container" style="margin-top: 1.5rem;">
	<div class="callout callout-amber row-wrap" style="justify-content: space-between;">
		<div style="max-width: 74ch;">
			<strong>{t.home.alphaNoticeTitle}:</strong>
			{t.home.alphaNoticeBody}
		</div>
		<a
			href={releasePageUrl(data.siteConfig.githubRepoUrl)}
			target="_blank"
			rel="noopener noreferrer"
			class="btn btn-sm btn-secondary"
		>
			GitHub Release {CURRENT_RELEASE_TAG} ↗
		</a>
	</div>
</section>

<section class="container page-section">
	<div class="stack-sm" style="margin-bottom: 1.5rem;">
		<h2>{t.home.pillarsTitle}</h2>
		<p style="max-width: 68ch;">{t.home.pillarsSubtitle}</p>
	</div>

	<div class="grid-3">
		{#each pillars as pillar (pillar.num)}
			<a href={pillar.href} class="card pillar-card stack-sm">
				<div class="row-wrap" style="justify-content: space-between;">
					<span class="pillar-num">{pillar.num}</span>
					<span class="badge">{pillar.badge}</span>
				</div>
				<h3>{pillar.title}</h3>
				<p style="margin: 0; font-size: 0.92rem;">{pillar.desc}</p>
			</a>
		{/each}
	</div>
</section>

<section class="container page-section" style="padding-top: 0.5rem;">
	<div class="grid-2">
		<div class="card stack-sm">
			<span class="badge badge-forest">Community Language Infrastructure</span>
			<h3>Akshar Language Lab Live Snapshot</h3>
			<p>
				Every accepted submission flows transparently from <code>Submission</code> →
				<code>Validation &amp; PII Filter</code> → <code>Community Verification</code> →
				<code>Akshar Corpus (CC0-1.0)</code> → <code>Akshar Engine</code>.
			</p>
			<div class="grid-4" style="margin-top: 0.25rem;">
				<div class="card-subtle">
					<div class="stat-value">{data.stats.verified}</div>
					<div class="stat-label">Verified</div>
				</div>
				<div class="card-subtle">
					<div class="stat-value">{data.stats.pending}</div>
					<div class="stat-label">Pending Review</div>
				</div>
				<div class="card-subtle">
					<div class="stat-value">{data.stats.total}</div>
					<div class="stat-label">Total Entries</div>
				</div>
				<div class="card-subtle">
					<div class="stat-value">CC0</div>
					<div class="stat-label">Public Domain</div>
				</div>
			</div>
			<div class="row-wrap" style="padding-top: 0.5rem;">
				<a href="/lab/transliteration" class="btn btn-sm btn-primary">Submit Transliteration</a>
				<a href="/lab/verify" class="btn btn-sm btn-secondary">Verify Pending Items</a>
			</div>
		</div>

		<div class="card stack-sm">
			<span class="badge">Upstream Acknowledgment</span>
			<h3>{t.home.upstreamTitle}</h3>
			<p>{t.home.upstreamBody}</p>
			<p style="margin-bottom: 0.5rem;">
				Akshar also publishes an independent, transparent <a href="/contributors">AI-Assisted
					Development Policy</a>: <em>“Built with AI. Maintained by humans. Open to everyone.”</em>
			</p>
			<div class="row-wrap">
				<a href="/licenses" class="btn btn-sm btn-secondary">Licenses &amp; NOTICE</a>
				<a href="/privacy" class="btn btn-sm btn-ghost">Privacy Commitments</a>
				<a href="/contributors" class="btn btn-sm btn-ghost">Contributors</a>
			</div>
		</div>
	</div>
</section>

<style>
	.hero {
		padding: 3.25rem 0 2rem;
		background:
			radial-gradient(circle at 85% 15%, var(--accent-soft), transparent 45%),
			linear-gradient(180deg, var(--bg-subtle) 0%, var(--bg) 100%);
		border-bottom: 1px solid var(--border);
	}

	.hero-grid {
		display: grid;
		grid-template-columns: 1.15fr 0.95fr;
		gap: 2rem;
		align-items: start;
	}

	.hero-lead {
		font-size: 1.08rem;
		max-width: 58ch;
		margin: 0;
	}

	.trust-pills {
		padding-top: 0.35rem;
	}

	.preview-card {
		box-shadow: var(--shadow-md);
	}

	.preview-output {
		min-height: 78px;
		padding: 0.95rem 1rem;
		border-radius: var(--radius-sm);
		background: var(--bg-subtle);
		border: 1px solid var(--border);
		font-size: 1.38rem;
		font-weight: 600;
		color: var(--text);
		word-break: break-word;
	}

	.chip-btn {
		font-family: var(--font-mono);
		font-size: 0.76rem;
		padding: 0.24rem 0.56rem;
		border-radius: 999px;
		border: 1px solid var(--border-strong);
		background: var(--bg-subtle);
		color: var(--text);
		cursor: pointer;
	}

	.chip-btn:hover {
		border-color: var(--accent);
		color: var(--accent);
	}

	.pillar-card {
		color: inherit;
		text-decoration: none;
		transition:
			transform 0.15s ease,
			border-color 0.15s ease;
	}

	.pillar-card:hover {
		text-decoration: none;
		border-color: var(--accent);
		transform: translateY(-2px);
	}

	.pillar-num {
		font-family: var(--font-mono);
		font-weight: 800;
		font-size: 0.85rem;
		color: var(--accent);
	}

	@media (max-width: 900px) {
		.hero-grid {
			grid-template-columns: 1fr;
		}
	}
</style>
