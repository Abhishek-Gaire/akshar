import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import {
	createAdminSessionValue,
	isAdminConfigured,
	setAdminSessionCookie,
	verifyAdminToken
} from '$lib/server/auth';
import { rateLimiter } from '$lib/server/rateLimit';

function safeClientIp(getAddress: () => string): string {
	try {
		return getAddress();
	} catch {
		return '127.0.0.1';
	}
}

export const POST: RequestHandler = async ({ request, cookies, url, getClientAddress }) => {
	const ip = safeClientIp(getClientAddress);
	const limit = rateLimiter.check(ip, 'admin_login');
	if (!limit.allowed) {
		return json(
			{
				ok: false,
				code: 'rate_limited',
				errors: [`Too many login attempts. Retry in ${limit.retryAfterSeconds} seconds.`]
			},
			{
				status: 429,
				headers: { 'Retry-After': String(limit.retryAfterSeconds) }
			}
		);
	}

	if (!isAdminConfigured()) {
		return json(
			{
				ok: false,
				code: 'admin_unconfigured',
				errors: [
					'ADMIN_API_TOKEN is not configured on this server. Set ADMIN_API_TOKEN in environment variables to enable moderation sign-in.'
				]
			},
			{ status: 503 }
		);
	}

	let body: { token?: string } | null = null;
	try {
		body = (await request.json()) as { token?: string };
	} catch {
		return json(
			{ ok: false, code: 'invalid_json', errors: ['Request body must be valid JSON.'] },
			{ status: 400 }
		);
	}

	if (!body?.token || !verifyAdminToken(body.token)) {
		return json(
			{ ok: false, code: 'invalid_credentials', errors: ['Invalid administrator token.'] },
			{ status: 401 }
		);
	}

	const sessionValue = createAdminSessionValue();
	if (!sessionValue) {
		return json(
			{ ok: false, code: 'session_error', errors: ['Unable to create admin session.'] },
			{ status: 500 }
		);
	}

	setAdminSessionCookie(cookies, sessionValue, url.protocol === 'https:');
	return json({ ok: true });
};
