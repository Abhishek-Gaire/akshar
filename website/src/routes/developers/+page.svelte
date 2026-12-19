<script lang="ts">
	import type { PageData } from './$types';
	import { githubBlobUrl, githubTreeUrl } from '$lib/releases';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();

	const apis = [
		{
			symbol: 'RomanizedNepaliTransliterator',
			summary: 'Hybrid phonetic syllable lattice + lexicon transliterator with bigram context, English code-switching preservation, and URL/email/@handle bypass.'
		},
		{
			symbol: 'DevanagariUnicodeComposer',
			summary: 'NFC Devanagari canonicalizer, accidental double-virama guard, conjunct handling, and optional Preeti visual-order pre-base इ-कार (ि) reordering.'
		},
		{
			symbol: 'DevanagariDeletionEngine',
			summary: 'Code-point-step Devanagari matra/virama deletion that preserves atomic emoji ZWJ/flag deletion and computes akshara cursor boundaries.'
		},
		{
			symbol: 'BakamanKeyMapper',
			summary: '47-key MPP/LTK Traditional Nepali Bakaman normal + shift mapping plus 11 Preeti half-consonant shift overrides.'
		},
		{
			symbol: 'NepaliWordPredictor & NepaliAutocorrectEngine',
			summary: 'Prefix completions, bigram next-word predictions, weighted edit-distance scoring, and conservative confidence-gated corrections.'
		},
		{
			symbol: 'BikramSambatCalendar & PreetiUnicodeConverter',
			summary: 'Verified Bikram Sambat (वि.सं.) ↔ Gregorian calendar conversion and bidirectional Preeti ↔ Unicode Devanagari text utilities.'
		}
	];
</script>

<svelte:head>
	<title>Developers &amp; Akshar SDK · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Akshar SDK · Kotlin Multiplatform · Apache-2.0</span>
		<h1>Build with Akshar Engine</h1>
		<p class="lead">
			Embed offline Nepali transliteration, Devanagari Unicode composition, Bakaman layout
			mapping, Bikram Sambat dates, and Preeti conversion directly into Android, JVM, or Apple apps
			using <code>:core:nepali-linguistics</code>.
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="callout callout-amber">
		<strong>Transparent Priority Note:</strong> The shared KMP linguistic core
		(<code>:core:nepali-linguistics</code>, including the compact <code>AKD1</code> v1 binary lexicon)
		is actively developed every release (35% focus) and compiles cleanly for JVM, Android, and Apple
		targets. However, <strong>public SemVer SDK stabilization (0%)</strong> and <strong>native iOS
		keyboard UI (0%)</strong> are intentionally deferred until Akshar Keyboard reaches daily-driver
		maturity on Android.
	</div>

	<div class="grid-3">
		<div class="card stack-sm">
			<span class="badge badge-forest">100% Offline</span>
			<h3>Zero Network Calls</h3>
			<p style="margin: 0;">
				Pure deterministic Kotlin Multiplatform code with zero HTTP clients, zero telemetry hooks,
				and zero external service keys required.
			</p>
		</div>
		<div class="card stack-sm">
			<span class="badge badge-crimson">Apache-2.0</span>
			<h3>Permissive Open Source</h3>
			<p style="margin: 0;">
				Ship in commercial, academic, civic, or open-source Nepali apps while respecting external
				data module licenses (e.g. LGPL-2.1 MPP lexicon kept separate).
			</p>
		</div>
		<div class="card stack-sm">
			<span class="badge">Cross-Platform</span>
			<h3>Android · JVM · iOS</h3>
			<p style="margin: 0;">
				Targets JVM 11 / Android and Apple XCFramework (<code>iosArm64</code> +
				<code>iosSimulatorArm64</code>) engineered for strict memory budgets.
			</p>
		</div>
	</div>

	<div class="grid-2">
		<div class="card stack-sm">
			<h3>Android / JVM Gradle Setup</h3>
			<p>Include the shared KMP core module directly from the Akshar workspace or Maven local publication:</p>
			<pre><code>// settings.gradle.kts
include(":core:nepali-linguistics")

// app/build.gradle.kts
dependencies &#123;
    implementation(project(":core:nepali-linguistics"))
&#125;</code></pre>
			<pre><code>import org.akshar.linguistics.RomanizedNepaliTransliterator

val engine = RomanizedNepaliTransliterator()
val candidates = engine.transliterate(
    romanizedWord = "hunchha",
    previousNepaliWord = "ढिला",
    maxCandidates = 5
)
// candidates.first().text == "हुन्छ"</code></pre>
		</div>

		<div class="card stack-sm">
			<h3>iOS - <code>NepaliLinguisticsKit.xcframework</code></h3>
			<p>
				Build the Apple XCFramework on macOS from the shared KMP module for SwiftUI apps and
				<code>UIInputViewController</code> keyboard extensions:
			</p>
			<pre><code>./gradlew :core:nepali-linguistics:assembleNepaliLinguisticsKitXCFramework</code></pre>
			<pre><code>import NepaliLinguisticsKit

let engine = RomanizedNepaliTransliterator()
let candidates = engine.transliterate(
    romanizedWord: "namaste",
    previousNepaliWord: nil,
    maxCandidates: 5
)</code></pre>
			<p class="form-hint" style="margin: 0;">
				Note: XCFramework compilation requires macOS with Xcode command-line tools. Native iOS
				keyboard UI integration and public SDK stability are deferred until Android daily-driver
				maturity.
			</p>
		</div>
	</div>

	<div class="stack-md">
		<h2>Core API Surface (<code>org.akshar.linguistics</code>)</h2>
		<div class="grid-2">
			{#each apis as api (api.symbol)}
				<div class="card stack-sm">
					<code style="align-self: flex-start;">{api.symbol}</code>
					<p style="margin: 0; font-size: 0.92rem;">{api.summary}</p>
				</div>
			{/each}
		</div>
	</div>

	<div class="row-wrap">
		<a
			href={githubTreeUrl(data.siteConfig.githubRepoUrl, 'core/nepali-linguistics')}
			target="_blank"
			rel="noopener noreferrer"
			class="btn btn-primary"
		>
			Browse :core:nepali-linguistics ↗
		</a>
		<a
			href={githubTreeUrl(data.siteConfig.githubRepoUrl, 'sdk')}
			target="_blank"
			rel="noopener noreferrer"
			class="btn btn-secondary"
		>
			Open sdk/ Packaging ↗
		</a>
		<a
			href={githubBlobUrl(data.siteConfig.githubRepoUrl, 'docs/IOS.md')}
			target="_blank"
			rel="noopener noreferrer"
			class="btn btn-ghost"
		>
			Read docs/IOS.md ↗
		</a>
	</div>
</section>
