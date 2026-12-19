import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { getContributionService } from '$lib/server/contributions';

export const GET: RequestHandler = async () => {
	const service = getContributionService();
	return json({
		ok: true,
		storage: service.storageMode,
		timestamp: new Date().toISOString()
	});
};
