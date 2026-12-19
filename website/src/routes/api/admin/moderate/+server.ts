import { json } from '@sveltejs/kit';
import type { RequestHandler } from './$types';
import { getContributionService } from '$lib/server/contributions';
import type { AdminModerationAction } from '$lib/server/types';

export const POST: RequestHandler = async ({ request, locals }) => {
	if (!locals.isAdmin) {
		return json(
			{ ok: false, code: 'unauthorized', errors: ['Administrator authentication required.'] },
			{ status: 401 }
		);
	}

	let body: {
		id?: string;
		action?: AdminModerationAction;
		reason?: string;
		actor?: string;
	} | null = null;
	try {
		body = (await request.json()) as {
			id?: string;
			action?: AdminModerationAction;
			reason?: string;
			actor?: string;
		};
	} catch {
		return json(
			{ ok: false, code: 'invalid_json', errors: ['Request body must be valid JSON.'] },
			{ status: 400 }
		);
	}

	if (!body?.id || !body?.action) {
		return json(
			{ ok: false, code: 'missing_fields', errors: ['Contribution id and moderation action are required.'] },
			{ status: 400 }
		);
	}

	const service = getContributionService();
	const result = await service.adminModerate(body.id, {
		actor: body.actor?.trim() || 'maintainer',
		action: body.action,
		reason: body.reason
	});

	if (!result.ok) {
		return json(
			{ ok: false, code: result.code, errors: result.errors },
			{ status: result.status }
		);
	}

	return json({ ok: true, contribution: result.data });
};
