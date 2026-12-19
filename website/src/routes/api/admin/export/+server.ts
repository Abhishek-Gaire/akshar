import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { getContributionService } from '$lib/server/contributions';
import type { ContributionKind } from '$lib/server/types';

export const GET: RequestHandler = async ({ locals, url }) => {
	if (!locals.isAdmin) {
		return json(
			{ ok: false, code: 'unauthorized', errors: ['Administrator authentication required.'] },
			{ status: 401 }
		);
	}

	const rawKind = url.searchParams.get('kind');
	const allowed = new Set(['transliteration', 'dictionary', 'sentence']);
	const kind = rawKind && allowed.has(rawKind) ? (rawKind as ContributionKind) : undefined;

	const service = getContributionService();
	const { jsonl, count } = await service.exportVerifiedJsonl(kind);
	const suffix = kind ? `-${kind}` : '';
	const filename = `akshar-lab-verified${suffix}.jsonl`;

	return new Response(jsonl, {
		status: 200,
		headers: {
			'Content-Type': 'application/x-ndjson; charset=utf-8',
			'Content-Disposition': `attachment; filename="${filename}"`,
			'X-Akshar-Verified-Count': String(count),
			'Cache-Control': 'no-store'
		}
	});
};
