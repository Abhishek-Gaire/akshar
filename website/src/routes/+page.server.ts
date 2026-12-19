import type { PageServerLoad } from './$types';
import { getContributionService } from '$lib/server/contributions';

export const load: PageServerLoad = async () => {
	const service = getContributionService();
	const stats = await service.getStats();
	return { stats };
};
