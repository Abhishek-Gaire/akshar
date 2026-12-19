import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { clearAdminSessionCookie } from '$lib/server/auth';

export const POST: RequestHandler = async ({ cookies, url }) => {
	clearAdminSessionCookie(cookies, url.protocol === 'https:');
	return json({ ok: true });
};
