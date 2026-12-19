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

import fs from 'node:fs';
import path from 'node:path';
import { describe, expect, it } from 'vitest';
import { COPY } from './i18n';
import {
	CURRENT_RELEASE_TAG,
	DOWNLOAD_EDITIONS,
	RELEASE_ARTIFACTS,
	buildSha256VerifyCommands,
	getReleaseArtifact,
	releaseDownloadUrl
} from './releases';
import {
	ANDROID_SCREENSHOTS,
	HERO_COLLAGE_GRAPHIC,
	LAYOUTS_STRIP_GRAPHIC
} from './screenshots';

describe('Release Metadata, Copy Sync & Screenshot Assets', () => {
	it('keeps i18n home copy synchronized dynamically with CURRENT_RELEASE_TAG', () => {
		expect(COPY.en.home.eyebrow).toContain(CURRENT_RELEASE_TAG);
		expect(COPY.en.home.alphaNoticeBody).toContain(CURRENT_RELEASE_TAG);
		expect(COPY.en.home.ctaDownload).toContain(CURRENT_RELEASE_TAG);
		expect(COPY.ne.home.eyebrow).toContain(CURRENT_RELEASE_TAG);
		expect(COPY.ne.home.alphaNoticeBody).toContain(CURRENT_RELEASE_TAG);
		expect(COPY.ne.home.ctaDownload).toContain(CURRENT_RELEASE_TAG);

		expect(COPY.en.home.eyebrow).not.toContain('v0.1.0-alpha.1');
		expect(COPY.ne.home.eyebrow).not.toContain('v0.1.0-alpha.1');
	});

	it('derives sha256sum verification commands dynamically from DOWNLOAD_EDITIONS', () => {
		expect(DOWNLOAD_EDITIONS).toBe(RELEASE_ARTIFACTS);
		const snippet = buildSha256VerifyCommands(DOWNLOAD_EDITIONS);

		for (const artifact of DOWNLOAD_EDITIONS) {
			expect(artifact.filename).toContain(CURRENT_RELEASE_TAG);
			if (artifact.sha256 !== null) {
				expect(artifact.sha256).toMatch(/^[a-f0-9]{64}$/);
				expect(snippet).toContain(`sha256sum ${artifact.filename}`);
				expect(snippet).toContain(`# Expected: ${artifact.sha256}`);
			} else {
				expect(snippet).toContain('SHA256SUMS.txt');
				expect(snippet).toContain(artifact.filename);
			}
		}

		expect(snippet).not.toContain('v0.1.0-alpha.1');
		const offline = getReleaseArtifact('offline');
		expect(offline.internetPermission).toBe(false);
		expect(releaseDownloadUrl('https://github.com/Rajsitaula/akshar', offline.filename)).toBe(
			`https://github.com/Rajsitaula/akshar/releases/download/${CURRENT_RELEASE_TAG}/${offline.filename}`
		);
	});

	it('references real physical-device screenshots present in website/static/screenshots/', () => {
		const staticDir = path.resolve(process.cwd(), 'static');
		const allAssets = [HERO_COLLAGE_GRAPHIC, LAYOUTS_STRIP_GRAPHIC, ...ANDROID_SCREENSHOTS];

		expect(ANDROID_SCREENSHOTS).toHaveLength(7);

		for (const asset of allAssets) {
			expect(asset.src.startsWith('/screenshots/')).toBe(true);
			expect(asset.width).toBeGreaterThan(0);
			expect(asset.height).toBeGreaterThan(0);
			expect(asset.altEn.trim().length).toBeGreaterThan(10);
			expect(asset.altNe.trim().length).toBeGreaterThan(10);

			const diskPath = path.join(staticDir, asset.src.replace(/^\/+/, ''));
			expect(fs.existsSync(diskPath), `Missing screenshot asset: ${diskPath}`).toBe(true);
		}
	});
});
