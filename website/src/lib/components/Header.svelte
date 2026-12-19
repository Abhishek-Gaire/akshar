<script lang="ts">
	import { page } from '$app/state';
	import { COPY } from '$lib/i18n';
	import { usePreferences } from '$lib/preferences.svelte';

	interface Props {
		githubRepoUrl: string;
	}

	let { githubRepoUrl }: Props = $props();
	const prefs = usePreferences();
	let mobileOpen = $state(false);

	const t = $derived(COPY[prefs.locale]);

	const navItems = $derived([
		{ href: '/download', label: t.nav.download },
		{ href: '/features', label: t.nav.features },
		{ href: '/playground', label: t.nav.playground },
		{ href: '/lab', label: t.nav.lab },
		{ href: '/corpus', label: t.nav.corpus },
		{ href: '/benchmark', label: t.nav.benchmark },
		{ href: '/developers', label: t.nav.developers },
		{ href: '/docs', label: t.nav.docs }
	]);

	function isActive(href: string): boolean {
		const path = page.url.pathname;
		return path === href || (href !== '/' && path.startsWith(href + '/'));
	}
</script>

<header class="site-header">
	<div class="container header-inner">
		<a href="/" class="brand" onclick={() => (mobileOpen = false)}>
			<span class="brand-mark deva" aria-hidden="true">अ</span>
			<span class="brand-text">
				<strong>{t.brandName}</strong>
				<span class="brand-sub deva">{t.brandDevanagari}</span>
			</span>
		</a>

		<nav class="desktop-nav" aria-label="Primary navigation">
			{#each navItems as item (item.href)}
				<a href={item.href} class:active={isActive(item.href)}>{item.label}</a>
			{/each}
		</nav>

		<div class="header-actions">
			<button
				type="button"
				class="pill-btn"
				onclick={() => prefs.toggleLocale()}
				aria-label="Toggle language between English and Nepali"
				title="Switch EN / नेपाली"
			>
				{prefs.locale === 'en' ? 'नेपाली' : 'EN'}
			</button>
			<button
				type="button"
				class="pill-btn"
				onclick={() => prefs.toggleTheme()}
				aria-label="Toggle light and dark theme"
				title="Toggle Light / Dark theme"
			>
				{prefs.theme === 'light' ? '☾' : '☀'}
			</button>
			<a
				href={githubRepoUrl}
				target="_blank"
				rel="noopener noreferrer"
				class="pill-btn hide-sm"
				aria-label="GitHub repository"
			>
				GitHub ↗
			</a>
			<button
				type="button"
				class="pill-btn menu-btn"
				aria-expanded={mobileOpen}
				aria-label="Toggle navigation menu"
				onclick={() => (mobileOpen = !mobileOpen)}
			>
				{mobileOpen ? '✕' : '☰'}
			</button>
		</div>
	</div>

	{#if mobileOpen}
		<nav class="mobile-nav" aria-label="Mobile navigation">
			<div class="container mobile-nav-inner">
				{#each navItems as item (item.href)}
					<a
						href={item.href}
						class:active={isActive(item.href)}
						onclick={() => (mobileOpen = false)}
					>
						{item.label}
					</a>
				{/each}
				<a href="/about" onclick={() => (mobileOpen = false)}>About</a>
				<a href="/privacy" onclick={() => (mobileOpen = false)}>Privacy</a>
				<a
					href={githubRepoUrl}
					target="_blank"
					rel="noopener noreferrer"
					onclick={() => (mobileOpen = false)}
				>
					GitHub ↗
				</a>
			</div>
		</nav>
	{/if}
</header>

<style>
	.site-header {
		position: sticky;
		top: 0;
		z-index: 40;
		background: color-mix(in srgb, var(--bg) 92%, transparent);
		backdrop-filter: blur(10px);
		border-bottom: 1px solid var(--border);
	}

	.header-inner {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: 1rem;
		min-height: 64px;
	}

	.brand {
		display: inline-flex;
		align-items: center;
		gap: 0.62rem;
		color: var(--text);
		text-decoration: none;
		flex-shrink: 0;
	}

	.brand:hover {
		text-decoration: none;
	}

	.brand-mark {
		display: grid;
		place-items: center;
		width: 36px;
		height: 36px;
		border-radius: 10px;
		background: var(--accent);
		color: #faf7f2;
		font-size: 1.35rem;
		font-weight: 800;
		line-height: 1;
	}

	.brand-text {
		display: flex;
		align-items: baseline;
		gap: 0.35rem;
		font-size: 1.06rem;
	}

	.brand-sub {
		font-size: 0.86rem;
		color: var(--text-muted);
		font-weight: 600;
	}

	.desktop-nav {
		display: flex;
		align-items: center;
		gap: 0.18rem;
		overflow-x: auto;
	}

	.desktop-nav a {
		color: var(--text-muted);
		font-size: 0.9rem;
		font-weight: 600;
		padding: 0.42rem 0.62rem;
		border-radius: 8px;
		white-space: nowrap;
		transition:
			background-color 0.14s ease,
			color 0.14s ease;
	}

	.desktop-nav a:hover {
		color: var(--text);
		background: var(--bg-subtle);
		text-decoration: none;
	}

	.desktop-nav a.active {
		color: var(--accent);
		background: var(--accent-soft);
	}

	.header-actions {
		display: flex;
		align-items: center;
		gap: 0.4rem;
		flex-shrink: 0;
	}

	.pill-btn {
		display: inline-flex;
		align-items: center;
		justify-content: center;
		min-height: 34px;
		padding: 0.25rem 0.68rem;
		border-radius: 8px;
		border: 1px solid var(--border-strong);
		background: var(--bg-elevated);
		color: var(--text);
		font-family: inherit;
		font-size: 0.83rem;
		font-weight: 650;
		cursor: pointer;
		text-decoration: none;
	}

	.pill-btn:hover {
		background: var(--bg-subtle);
		text-decoration: none;
	}

	.menu-btn {
		display: none;
	}

	.mobile-nav {
		border-top: 1px solid var(--border);
		background: var(--bg-elevated);
	}

	.mobile-nav-inner {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: 0.35rem;
		padding: 0.9rem 1.25rem 1.2rem;
	}

	.mobile-nav a {
		color: var(--text);
		font-weight: 600;
		font-size: 0.94rem;
		padding: 0.55rem 0.7rem;
		border-radius: 8px;
	}

	.mobile-nav a.active {
		background: var(--accent-soft);
		color: var(--accent);
	}

	@media (max-width: 960px) {
		.desktop-nav,
		.hide-sm {
			display: none;
		}
		.menu-btn {
			display: inline-flex;
		}
	}
</style>
