<script lang="ts">
	import type { PageData } from './$types';
	import { pickText } from '$lib/i18n';
	import { usePreferences } from '$lib/preferences.svelte';
	import {
		CURRENT_RELEASE_TAG,
		RELEASE_ARTIFACTS,
		releaseDownloadUrl,
		releasePageUrl
	} from '$lib/releases';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();
	const prefs = usePreferences();
	let copiedId = $state<string | null>(null);

	async function copySha(id: string, sha: string) {
		if (typeof navigator !== 'undefined' && navigator.clipboard) {
			await navigator.clipboard.writeText(sha);
			copiedId = id;
			setTimeout(() => {
				if (copiedId === id) copiedId = null;
			}, 2000);
		}
	}
</script>

<svelte:head>
	<title>Download Akshar {CURRENT_RELEASE_TAG} · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Android Alpha Pre-Release · {CURRENT_RELEASE_TAG}</span>
		<h1>{pickText(prefs.locale, 'Download Akshar Keyboard', 'अक्षर किबोर्ड डाउनलोड गर्नुहोस्')}</h1>
		<p class="lead">
			{pickText(
				prefs.locale,
				'Choose between the Strict Offline Edition (zero INTERNET permission) or the Full Edition (optional connected voice/handwriting features). Always verify the SHA-256 checksum against the official GitHub Release.',
				'पूर्ण अफलाइन संस्करण (शून्य इन्टरनेट अनुमति) वा पूर्ण संस्करण (ऐच्छिक भ्वाइस/हस्तलेखन सुविधा) छान्नुहोस्। डाउनलोडपछि SHA-256 चेकसम अवश्य रुजु गर्नुहोस्।'
			)}
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="callout callout-amber">
		<strong>Alpha Debug Build Notice:</strong> <code>{CURRENT_RELEASE_TAG}</code> provides signed debug
		APKs directly from GitHub Releases for early community testing on Android 8.0+ (API 26+). The
		debug package ID (<code>org.akshar.keyboard.debug</code>) installs cleanly side-by-side without
		replacing your existing keyboard.
	</div>

	<div class="grid-2">
		{#each RELEASE_ARTIFACTS as artifact (artifact.id)}
			{@const url = releaseDownloadUrl(data.siteConfig.githubRepoUrl, artifact.filename)}
			<article class="card stack-md">
				<div class="row-wrap" style="justify-content: space-between;">
					<span class={`badge ${artifact.internetPermission ? 'badge-amber' : 'badge-forest'}`}>
						{pickText(prefs.locale, artifact.badgeEn, artifact.badgeNe)}
					</span>
					<span class="badge">{CURRENT_RELEASE_TAG}</span>
				</div>

				<div>
					<h2>{pickText(prefs.locale, artifact.nameEn, artifact.nameNe)}</h2>
					<code style="font-size: 0.8rem;">{artifact.filename}</code>
				</div>

				<ul class="clean-list">
					{#each pickText(prefs.locale, 'en', 'ne') === 'ne' ? artifact.highlightsNe : artifact.highlightsEn as point (point)}
						<li>{point}</li>
					{/each}
				</ul>

				<div class="stack-sm">
					<div class="row-wrap" style="justify-content: space-between;">
						<strong style="font-size: 0.84rem;">SHA-256 Checksum</strong>
						<button
							type="button"
							class="btn btn-sm btn-ghost"
							onclick={() => copySha(artifact.id, artifact.sha256)}
						>
							{copiedId === artifact.id ? 'Copied ✓' : 'Copy SHA-256'}
						</button>
					</div>
					<div class="sha-box">{artifact.sha256}</div>
				</div>

				<div class="row-wrap">
					<a href={url} class="btn btn-primary" rel="noopener noreferrer">
						Download APK ↓
					</a>
					<a
						href={releasePageUrl(data.siteConfig.githubRepoUrl)}
						target="_blank"
						rel="noopener noreferrer"
						class="btn btn-secondary"
					>
						Release Notes ↗
					</a>
				</div>
			</article>
		{/each}
	</div>

	<div class="card stack-sm">
		<h3>Verify Your Downloaded APK</h3>
		<p>On Linux, macOS, or Termux, verify the cryptographic SHA-256 hash before installing:</p>
		<pre><code>sha256sum akshar-v0.1.0-alpha.1-offline-debug.apk
# Expected: 61165a55470f3e7ecd3819545c3edb5d6e6e9489771cebbbbedc64e8def18618

sha256sum akshar-v0.1.0-alpha.1-full-debug.apk
# Expected: fbedab2b973ed537cb8a9d1a812fe55e49c43186c219f56cd83319f093957593</code></pre>
		<p style="margin-bottom: 0;">
			Official GitHub Release page:
			<a
				href={releasePageUrl(data.siteConfig.githubRepoUrl)}
				target="_blank"
				rel="noopener noreferrer"
			>
				{releasePageUrl(data.siteConfig.githubRepoUrl)}
			</a>
		</p>
	</div>

	<div class="grid-2">
		<div class="card stack-sm">
			<span class="badge">iOS Roadmap (Honest Status)</span>
			<h3>iOS &amp; iPadOS - Upcoming</h3>
			<p>
				There is <strong>no iOS download yet</strong>. Akshar’s shared Kotlin Multiplatform core
				(<code>:core:nepali-linguistics</code>) already compiles with Apple target definitions
				(<code>iosArm64</code> / <code>iosSimulatorArm64</code>) designed to fit comfortably inside
				iOS keyboard extensions’ 30–60 MB Jetsam memory ceiling.
			</p>
			<p style="margin-bottom: 0;">
				The native SwiftUI companion app and <code>UIInputViewController</code> keyboard extension
				are planned for Phase 6, with core offline typing working without requiring “Allow Full
				Access”. See the <a href="/roadmap">Roadmap</a> and <a href="/developers">SDK docs</a>.
			</p>
		</div>

		<div class="card stack-sm">
			<span class="badge badge-forest">Install &amp; Enable on Android</span>
			<h3>Quick Setup Steps</h3>
			<ol class="clean-list">
				<li>Download your preferred APK above and verify its SHA-256 checksum.</li>
				<li>Install the APK (allow installation from your browser/file manager if prompted).</li>
				<li>Open <strong>Akshar</strong> → follow the setup wizard to enable Akshar in Android System Settings.</li>
				<li>Switch layouts anytime via the globe key: Bakaman, Romanized Nepali, Direct Alphabet, and English QWERTY.</li>
			</ol>
		</div>
	</div>
</section>

<style>
	.clean-list {
		margin: 0;
		padding-left: 1.2rem;
		display: flex;
		flex-direction: column;
		gap: 0.42rem;
		color: var(--text-muted);
		font-size: 0.93rem;
	}
</style>
