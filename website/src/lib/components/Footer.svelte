<script lang="ts">
	import { COPY } from '$lib/i18n';
	import { usePreferences } from '$lib/preferences.svelte';

	interface Props {
		githubRepoUrl: string;
	}

	let { githubRepoUrl }: Props = $props();
	const prefs = usePreferences();
	const t = $derived(COPY[prefs.locale]);
</script>

<footer class="site-footer">
	<div class="container">
		<div class="footer-grid">
			<div class="footer-brand">
				<div class="row-wrap">
					<span class="footer-mark deva">अ</span>
					<div>
						<strong>Akshar · अक्षर</strong>
						<div class="footer-tag">{t.tagline}</div>
					</div>
				</div>
				<p class="footer-copy">{t.footer.upstreamCredit}</p>
				<div class="badge badge-forest">{t.footer.privacyBadge}</div>
			</div>

			<div class="footer-col">
				<h4>{t.footer.product}</h4>
				<ul>
					<li><a href="/download">{t.nav.download}</a></li>
					<li><a href="/features">{t.nav.features}</a></li>
					<li><a href="/playground">{t.nav.playground}</a></li>
					<li><a href="/roadmap">Roadmap</a></li>
					<li><a href="/changelog">Changelog</a></li>
				</ul>
			</div>

			<div class="footer-col">
				<h4>{t.footer.ecosystem}</h4>
				<ul>
					<li><a href="/lab">{t.nav.lab}</a></li>
					<li><a href="/lab/verify">{t.common.verifyQueue}</a></li>
					<li><a href="/corpus">{t.nav.corpus}</a></li>
					<li><a href="/benchmark">{t.nav.benchmark}</a></li>
					<li><a href="/developers">{t.nav.developers}</a></li>
				</ul>
			</div>

			<div class="footer-col">
				<h4>{t.footer.governance}</h4>
				<ul>
					<li><a href="/about">About Akshar</a></li>
					<li><a href="/privacy">Privacy Policy</a></li>
					<li><a href="/security">Security</a></li>
					<li><a href="/licenses">Licenses &amp; Notices</a></li>
					<li><a href="/contributors">Contributors</a></li>
					<li><a href="/docs">{t.nav.docs}</a></li>
					<li><a href="/admin">{t.common.admin}</a></li>
				</ul>
			</div>
		</div>

		<div class="footer-bottom">
			<span>© 2026 The Akshar Contributors · Apache License 2.0 (Software) · CC0-1.0 (Lab Corpus)</span>
			<div class="row-wrap">
				<a href={githubRepoUrl} target="_blank" rel="noopener noreferrer">GitHub</a>
				<span>·</span>
				<a href="https://github.com/florisboard/florisboard" target="_blank" rel="noopener noreferrer">
					Upstream FlorisBoard
				</a>
			</div>
		</div>
	</div>
</footer>

<style>
	.site-footer {
		margin-top: 4rem;
		border-top: 1px solid var(--border);
		background: var(--bg-subtle);
		padding: 3rem 0 2rem;
	}

	.footer-grid {
		display: grid;
		grid-template-columns: 1.7fr repeat(3, 1fr);
		gap: 2rem;
		padding-bottom: 2rem;
		border-bottom: 1px solid var(--border);
	}

	.footer-mark {
		display: grid;
		place-items: center;
		width: 34px;
		height: 34px;
		border-radius: 9px;
		background: var(--accent);
		color: #faf7f2;
		font-weight: 800;
		font-size: 1.25rem;
	}

	.footer-tag {
		font-size: 0.85rem;
		color: var(--text-muted);
	}

	.footer-copy {
		margin: 0.85rem 0 1rem;
		font-size: 0.88rem;
		max-width: 44ch;
	}

	.footer-col h4 {
		font-size: 0.82rem;
		text-transform: uppercase;
		letter-spacing: 0.05em;
		color: var(--text-muted);
		margin-bottom: 0.75rem;
	}

	.footer-col ul {
		list-style: none;
		margin: 0;
		padding: 0;
		display: flex;
		flex-direction: column;
		gap: 0.45rem;
	}

	.footer-col a {
		color: var(--text);
		font-size: 0.9rem;
	}

	.footer-col a:hover {
		color: var(--accent);
	}

	.footer-bottom {
		display: flex;
		flex-wrap: wrap;
		justify-content: space-between;
		align-items: center;
		gap: 0.75rem;
		padding-top: 1.25rem;
		font-size: 0.83rem;
		color: var(--text-muted);
	}

	@media (max-width: 860px) {
		.footer-grid {
			grid-template-columns: 1fr 1fr;
		}
		.footer-brand {
			grid-column: 1 / -1;
		}
	}

	@media (max-width: 520px) {
		.footer-grid {
			grid-template-columns: 1fr;
		}
	}
</style>
