<script lang="ts">
	import { page } from '$app/state';
</script>

<svelte:head>
	<title>{page.status} · Akshar (अक्षर)</title>
</svelte:head>

<section class="container page-section">
	<div class="card stack-md" style="max-width: 620px; margin: 2rem auto;">
		<span class="badge badge-crimson">HTTP {page.status}</span>
		<h1>{page.error?.message || 'Page not found'}</h1>
		<p>
			The page you requested could not be found in the Akshar ecosystem portal. You can return home,
			try the Romanized Nepali Playground, or browse Akshar Lab.
		</p>
		<div class="row-wrap">
			<a href="/" class="btn btn-primary">Return Home</a>
			<a href="/playground" class="btn btn-secondary">Playground</a>
			<a href="/lab" class="btn btn-ghost">Akshar Lab</a>
		</div>
	</div>
</section>
