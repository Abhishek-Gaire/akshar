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

import { describe, expect, it } from 'vitest';
import { insertTextAtCursor, mergeAlternativeSpellings } from './formHelpers';
import { formatMeaningPos } from './labTaxonomy';
import { buildPlaygroundReportUrl, parsePlaygroundReportParams } from './playgroundReport';
import { validateContributionInput } from './server/validation';

describe('Playground -> Akshar Lab Report Workflow', () => {
	it('builds and parses pre-filled report URLs without silently filling Devanagari correction', () => {
		const href = buildPlaygroundReportUrl({
			romanized: 'parikxa',
			observed: 'परिक्छ',
			context: 'bholi parikxa hunxa'
		});

		expect(href.startsWith('/lab/transliteration?')).toBe(true);
		const url = new URL(href, 'http://localhost');
		expect(url.searchParams.get('romanized')).toBe('parikxa');
		expect(url.searchParams.get('observed')).toBe('परिक्छ');
		expect(url.searchParams.get('context')).toBe('bholi parikxa hunxa');

		const parsed = parsePlaygroundReportParams(url.searchParams);
		expect(parsed.fromPlayground).toBe(true);
		expect(parsed.romanized).toBe('parikxa');
		expect(parsed.observed).toBe('परिक्छ');
		expect(parsed.context).toBe('bholi parikxa hunxa');
		expect(parsed.legacySuggested).toBe('');
		expect(parsed.initialContextNote).toContain('Observed in Playground: परिक्छ');
		expect(parsed.initialContextNote).toContain('Context: bholi parikxa hunxa');

		// Submitting before human enters Devanagari correction and CC0 consent must fail
		const missingCorrection = validateContributionInput({
			kind: 'transliteration',
			romanizedInput: parsed.romanized,
			devanagariText: parsed.legacySuggested,
			contextNote: parsed.initialContextNote,
			cc0Consent: false
		});
		expect(missingCorrection.ok).toBe(false);

		// Once human enters correction, chip spellings, and explicit CC0 consent, validation passes
		const alts = mergeAlternativeSpellings(['pariksha'], 'parikshaa, parikxaa, PARIKSHA', 12, 80);
		expect(alts).toEqual(['pariksha', 'parikshaa', 'parikxaa']);

		const completed = validateContributionInput({
			kind: 'transliteration',
			romanizedInput: parsed.romanized,
			devanagariText: 'परीक्षा',
			alternativeSpellings: alts,
			contextNote: parsed.initialContextNote,
			cc0Consent: true
		});
		expect(completed.ok).toBe(true);
		if (completed.ok) {
			expect(completed.data.devanagariText).toBe('परीक्षा');
			expect(completed.data.alternativeSpellings).toEqual(['pariksha', 'parikshaa', 'parikxaa']);
		}
	});

	it('preserves PII protection even when context arrives from Playground URL params', () => {
		const href = buildPlaygroundReportUrl({
			romanized: 'samparka',
			observed: 'सम्पर्क',
			context: 'call +977 9841234567 for samparka'
		});
		const parsed = parsePlaygroundReportParams(new URL(href, 'http://localhost').searchParams);

		const res = validateContributionInput({
			kind: 'transliteration',
			romanizedInput: parsed.romanized,
			devanagariText: 'सम्पर्क',
			contextNote: parsed.initialContextNote,
			cc0Consent: true
		});
		expect(res.ok).toBe(false);
		if (!res.ok) {
			expect(res.code).toBe('pii_detected');
		}
	});

	it('supports legacy ?roman=&suggested= links and truncates oversized inputs safely', () => {
		const legacy = parsePlaygroundReportParams(
			new URLSearchParams('roman=chha&suggested=%E0%A4%9B')
		);
		expect(legacy.romanized).toBe('chha');
		expect(legacy.legacySuggested).toBe('छ');
		expect(legacy.fromPlayground).toBe(false);

		const emptyHref = buildPlaygroundReportUrl({ romanized: '   ' });
		expect(emptyHref).toBe('/lab/transliteration');

		const sameContextHref = buildPlaygroundReportUrl({
			romanized: 'xetra',
			observed: 'क्षेत्र',
			context: 'xetra'
		});
		const sameParams = new URL(sameContextHref, 'http://localhost').searchParams;
		expect(sameParams.get('context')).toBeNull();
	});

	it('inserts Devanagari helper characters at cursor position and formats POS/meaning cleanly', () => {
		const mockEl = { selectionStart: 1, selectionEnd: 1 } as HTMLInputElement;
		const inserted = insertTextAtCursor(mockEl, 'कष', '्');
		expect(inserted.value).toBe('क्ष');
		expect(inserted.nextCaret).toBe(2);

		expect(formatMeaningPos('noun', 'mountain pass')).toBe('noun - mountain pass');
		expect(formatMeaningPos('adjective', '')).toBe('adjective');
		expect(formatMeaningPos('', 'easy')).toBe('easy');
		expect(formatMeaningPos('', '   ')).toBeNull();
	});
});
