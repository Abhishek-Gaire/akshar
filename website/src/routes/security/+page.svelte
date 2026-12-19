<script lang="ts">
	import type { PageData } from './$types';
	import { githubBlobUrl } from '$lib/releases';

	interface Props {
		data: PageData;
	}

	let { data }: Props = $props();

	const defenses = [
		{
			area: 'Sensitive-Field & Clipboard Hardening',
			detail:
				'Respects Android password/PIN/OTP input flags, IME_FLAG_NO_PERSONALIZED_LEARNING, Android 13+ EXTRA_IS_SENSITIVE clipboard masking, and Incognito mode so secrets never enter suggestions or persistent logs.'
		},
		{
			area: 'Zip-Slip & Zip-Bomb Defense',
			detail:
				'Imported .flex theme/extension packages and external dictionary archives enforce canonical path validation (blocking "../" traversal) and strict decompressed byte limits to prevent denial-of-service.'
		},
		{
			area: 'Zero-INTERNET Manifest Gate',
			detail:
				'CI inspects the merged AndroidManifest.xml of the Strict Offline Edition on every build and fails immediately if android.permission.INTERNET is introduced transitively.'
		},
		{
			area: 'Akshar Lab Anti-Abuse & PII Defense',
			detail:
				'Public Lab endpoints enforce Cloudflare Turnstile verification, per-IP sliding-window rate limits, duplicate SHA-256 hashing, automated PII blocking (emails, phone numbers, 13–19 digit card numbers, passwords/tokens), and constant-time signed HttpOnly SameSite=Strict admin sessions.'
		}
	];
</script>

<svelte:head>
	<title>Security &amp; Threat Model · Akshar (अक्षर)</title>
</svelte:head>

<section class="page-header">
	<div class="container">
		<span class="eyebrow">Security-Sensitive Software</span>
		<h1>Security &amp; Vulnerability Disclosure</h1>
		<p class="lead">
			Keyboard applications and public linguistic portals are high-trust attack surfaces. We publish
			our threat model openly and coordinate private vulnerability disclosures responsibly.
		</p>
	</div>
</section>

<section class="container stack-lg">
	<div class="grid-2">
		{#each defenses as item (item.area)}
			<article class="card stack-sm">
				<h3>{item.area}</h3>
				<p style="margin: 0; font-size: 0.93rem;">{item.detail}</p>
			</article>
		{/each}
	</div>

	<div class="callout callout-crimson stack-sm">
		<h2 style="font-size: 1.25rem; margin: 0;">Responsible Vulnerability Disclosure</h2>
		<p style="margin: 0;">
			<strong>Please DO NOT report security or privacy vulnerabilities in public GitHub issues or
				pull requests.</strong> Submit private reports via GitHub Security Advisories using
			synthetic/dummy reproduction inputs only (never include real passwords, OTPs, or personal
			messages).
		</p>
		<div class="row-wrap" style="padding-top: 0.35rem;">
			<a
				href={`${data.siteConfig.githubRepoUrl}/security/advisories/new`}
				target="_blank"
				rel="noopener noreferrer"
				class="btn btn-sm btn-primary"
			>
				Report Privately via GitHub Security Advisories ↗
			</a>
			<a
				href={githubBlobUrl(data.siteConfig.githubRepoUrl, 'docs/THREAT_MODEL.md')}
				target="_blank"
				rel="noopener noreferrer"
				class="btn btn-sm btn-secondary"
			>
				Read docs/THREAT_MODEL.md ↗
			</a>
			<a
				href={githubBlobUrl(data.siteConfig.githubRepoUrl, 'docs/LAB_MODERATION.md')}
				target="_blank"
				rel="noopener noreferrer"
				class="btn btn-sm btn-ghost"
			>
				Read docs/LAB_MODERATION.md ↗
			</a>
		</div>
	</div>

	<div class="card stack-sm">
		<h3>Response Targets</h3>
		<ul class="clean-list">
			<li><strong>Acknowledgment:</strong> Within 72 hours of private advisory receipt.</li>
			<li><strong>Triage &amp; Severity Assessment:</strong> Within 7 days.</li>
			<li><strong>Coordinated Disclosure:</strong> Patch verification, researcher credit (optional), and public advisory publication once fixed builds are shipped.</li>
		</ul>
	</div>
</section>

<style>
	.clean-list {
		margin: 0;
		padding-left: 1.2rem;
		display: flex;
		flex-direction: column;
		gap: 0.4rem;
		color: var(--text-muted);
		font-size: 0.93rem;
	}
</style>
