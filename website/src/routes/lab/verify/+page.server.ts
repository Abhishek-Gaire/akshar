import type { PageServerLoad } from './$types';
import { getContributionService } from '$lib/server/contributions';
import type { ContributionKind, ContributionStatus } from '$lib/server/types';

export const load: PageServerLoad = async ({ url }) => {
	const service = getContributionService();
	const rawStatus = url.searchParams.get('status') ?? 'pending';
	const rawKind = url.searchParams.get('kind') ?? 'all';

	const validStatuses = new Set(['pending', 'verified', 'rejected', 'disputed', 'all']);
	const validKinds = new Set(['transliteration', 'dictionary', 'sentence', 'all']);

	const status = (validStatuses.has(rawStatus) ? rawStatus : 'pending') as
		| ContributionStatus
		| 'all';
	const kind = (validKinds.has(rawKind) ? rawKind : 'all') as ContributionKind | 'all';

	const [items, stats] = await Promise.all([
		service.listContributions({ status, kind, limit: 60 }),
		service.getStats()
	]);

	return { items, stats, initialStatus: status, initialKind: kind };
};
