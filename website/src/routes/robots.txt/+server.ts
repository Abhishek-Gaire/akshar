import type { RequestHandler } from './$types';
import { getServerConfig } from '$lib/server/config';

export const GET: RequestHandler = ({ url }) => {
	const cfg = getServerConfig();
	const origin = cfg.appUrl || url.origin;
	const lines = [
		'User-agent: *',
		'Allow: /',
		'Disallow: /admin',
		'Disallow: /api/',
		'',
		`Sitemap: ${origin}/sitemap.xml`,
		''
	];

	return new Response(lines.join('\n'), {
		headers: {
			'Content-Type': 'text/plain; charset=utf-8',
			'Cache-Control': 'public, max-age=3600'
		}
	});
};
