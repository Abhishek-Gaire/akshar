<script lang="ts">
	import { onMount } from 'svelte';

	interface Props {
		siteKey: string;
		onToken: (token: string) => void;
		resetKey?: number;
	}

	let { siteKey, onToken, resetKey = 0 }: Props = $props();
	let containerEl = $state<HTMLDivElement | null>(null);
	let widgetId = $state<string | null>(null);

	function renderWidget() {
		if (!siteKey || !containerEl || !window.turnstile) return;
		if (widgetId) {
			window.turnstile.remove(widgetId);
			widgetId = null;
		}
		widgetId = window.turnstile.render(containerEl, {
			sitekey: siteKey,
			callback: (token: string) => onToken(token),
			'expired-callback': () => onToken(''),
			'error-callback': () => onToken('')
		});
	}

	onMount(() => {
		if (!siteKey) return;

		if (window.turnstile) {
			renderWidget();
			return;
		}

		const existing = document.querySelector<HTMLScriptElement>(
			'script[src*="challenges.cloudflare.com/turnstile"]'
		);
		if (existing) {
			existing.addEventListener('load', renderWidget, { once: true });
			return;
		}

		const script = document.createElement('script');
		script.src = 'https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit';
		script.async = true;
		script.defer = true;
		script.addEventListener('load', renderWidget, { once: true });
		document.head.appendChild(script);

		return () => {
			if (widgetId && window.turnstile) {
				window.turnstile.remove(widgetId);
			}
		};
	});

	$effect(() => {
		if (resetKey > 0 && widgetId && window.turnstile) {
			window.turnstile.reset(widgetId);
			onToken('');
		}
	});
</script>

{#if siteKey}
	<div class="turnstile-box">
		<div bind:this={containerEl}></div>
	</div>
{:else}
	<div class="callout" role="status">
		<strong>Anti-Spam Check (Local / Dev Mode):</strong> Cloudflare Turnstile is not configured
		(<code>PUBLIC_TURNSTILE_SITE_KEY</code> unset). Submissions remain protected by rate limiting,
		duplicate hashing, and strict PII filtering.
	</div>
{/if}

<style>
	.turnstile-box {
		min-height: 66px;
		display: flex;
		align-items: center;
	}
</style>
