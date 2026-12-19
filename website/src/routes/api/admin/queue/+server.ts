import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { getContributionService } from '$lib/server/contributions';

export const GET: RequestHandler = async ({ locals }) => {
	if (!locals.isAdmin) {
		return json(
			{ ok: false, code: 'unauthorized', errors: ['Administrator authentication required.'] },
			{ status: 401 }
		);
	}

	const service = getContributionService();
	const overview = await service.getAdminOverview();
	return json({ ok: true, ...overview });
};
