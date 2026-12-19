/*
 * Copyright (C) 2026 The Akshar Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

/**
 * Runtime server & public configuration loaded strictly from environment variables.
 * Never hardcodes an assumed production domain.
 */

export interface SiteConfig {
	appUrl: string;
	githubRepoUrl: string;
	turnstileSiteKey: string;
	turnstileEnabled: boolean;
}

export interface ServerConfig extends SiteConfig {
	databaseUrl: string;
	turnstileSecretKey: string;
	adminApiToken: string;
	adminSessionSecret: string;
	nodeEnv: string;
}

export const DEFAULT_GITHUB_REPO_URL = 'https://github.com/Rajsitaula/akshar';

export function getServerConfig(): ServerConfig {
	const githubRepoUrl = (process.env.PUBLIC_GITHUB_REPO_URL || DEFAULT_GITHUB_REPO_URL).replace(
		/\/+$/,
		''
	);
	const appUrl = (process.env.PUBLIC_SITE_URL || process.env.PUBLIC_APP_URL || '').replace(
		/\/+$/,
		''
	);
	const turnstileSiteKey = (process.env.PUBLIC_TURNSTILE_SITE_KEY || '').trim();
	const turnstileSecretKey = (process.env.TURNSTILE_SECRET_KEY || '').trim();
	const adminApiToken = (process.env.ADMIN_API_TOKEN || '').trim();
	const adminSessionSecret = (
		process.env.ADMIN_SESSION_SECRET ||
		process.env.ADMIN_API_TOKEN ||
		''
	).trim();

	return {
		appUrl,
		githubRepoUrl,
		turnstileSiteKey,
		turnstileEnabled: Boolean(turnstileSiteKey && turnstileSecretKey),
		databaseUrl: (process.env.DATABASE_URL || '').trim(),
		turnstileSecretKey,
		adminApiToken,
		adminSessionSecret,
		nodeEnv: process.env.NODE_ENV || 'development'
	};
}

export function getPublicSiteConfig(): SiteConfig {
	const cfg = getServerConfig();
	return {
		appUrl: cfg.appUrl,
		githubRepoUrl: cfg.githubRepoUrl,
		turnstileSiteKey: cfg.turnstileSiteKey,
		turnstileEnabled: cfg.turnstileEnabled
	};
}
