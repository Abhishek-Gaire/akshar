import type { PageServerLoad } from './$types';
import { isAdminConfigured } from '$lib/server/auth';
import { getContributionService } from '$lib/server/contributions';

export const load: PageServerLoad = async ({ locals }) => {
	const configured = isAdminConfigured();
	if (!locals.isAdmin) {
		return {
			authenticated: false,
			configured,
			overview: null
		};
	}

	const service = getContributionService();
	const overview = await service.getAdminOverview();
	return {
		authenticated: true,
		configured,
		overview
	};
};
