import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { getStore } from '$lib/server/db';

export const GET: RequestHandler = async () => {
	const store = getStore();
	try {
		if (process.env.AKSHAR_REQUIRE_POSTGRES === 'true' && store.mode !== 'postgres') {
			throw new Error('PostgreSQL required');
		}
		await store.checkHealth();
		return json({ ok: true, storage: store.mode }, { headers: { 'cache-control': 'no-store' } });
	} catch {
		return json({ ok: false, storage: store.mode }, { status: 503, headers: { 'cache-control': 'no-store' } });
	}
};
