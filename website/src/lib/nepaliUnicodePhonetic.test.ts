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
import {
	AKSHAR_LAYOUT_COMPARISON,
	DEVANAGARI_VIRAMA,
	DOTTED_CIRCLE,
	NEPALI_UNICODE_PHONETIC_FACES,
	NEPALI_UNICODE_PHONETIC_KEYS,
	NEPALI_UNICODE_PHONETIC_ROWS,
	PRACTICE_WORDS,
	appendPhoneticValue,
	backspaceCodePoint,
	composePhoneticKeystrokes,
	decomposeWordToKeystrokes,
	inspectUnicodeCodePoints
} from './nepaliUnicodePhonetic';

describe('Direct Nepali Unicode Phonetic (nepali_unicode_phonetic)', () => {
	it('defines the exact 11-11-8 mobile grid with all 30 Normal and 30 Shift keys', () => {
		const [row1, row2, row3] = NEPALI_UNICODE_PHONETIC_ROWS;

		expect(row1).toHaveLength(11);
		expect(row2).toHaveLength(11);
		expect(row3).toHaveLength(8);
		expect(NEPALI_UNICODE_PHONETIC_KEYS).toHaveLength(30);
		expect(NEPALI_UNICODE_PHONETIC_FACES).toHaveLength(60);

		// Digit hints 1..0 on Row 1 keys 1..10, none on key 11
		expect(row1.map((k) => k.digitHint)).toEqual([
			'1',
			'2',
			'3',
			'4',
			'5',
			'6',
			'7',
			'8',
			'9',
			'0',
			undefined
		]);

		// Verify exact Normal & Shift keycap labels
		expect(row1.map((k) => k.normal.label)).toEqual([
			'ट',
			'◌ौ',
			'◌े',
			'र',
			'त',
			'य',
			'◌ु',
			'◌ि',
			'◌ो',
			'प',
			'इ'
		]);
		expect(row1.map((k) => k.shift.label)).toEqual([
			'ठ',
			'औ',
			'◌ै',
			'◌ृ',
			'थ',
			'ञ',
			'◌ू',
			'◌ी',
			'ओ',
			'फ',
			'ई'
		]);

		expect(row2.map((k) => k.normal.label)).toEqual([
			'◌ा',
			'स',
			'द',
			'उ',
			'ग',
			'ह',
			'ज',
			'क',
			'ल',
			'ए',
			'ॐ'
		]);
		expect(row2.map((k) => k.shift.label)).toEqual([
			'आ',
			'श',
			'ध',
			'ऊ',
			'घ',
			'अ',
			'झ',
			'ख',
			'॥',
			'ऐ',
			'◌ः'
		]);

		expect(row3.map((k) => k.normal.label)).toEqual(['ष', 'ड', 'च', 'व', 'ब', 'न', 'म', '◌्']);
		expect(row3.map((k) => k.shift.label)).toEqual(['ऋ', 'ढ', 'छ', '◌ँ', 'भ', 'ण', '◌ं', 'ङ']);

		// Verify all 60 emitted Unicode values are unique and non-empty
		const allValues = NEPALI_UNICODE_PHONETIC_FACES.map((entry) => entry.face.value);
		expect(new Set(allValues).size).toBe(60);
	});

	it('displays U+25CC on combining keycaps ONLY and emits ZERO U+25CC in values or output', () => {
		const expectedCombiningLabels = [
			'◌ौ',
			'◌े',
			'◌ै',
			'◌ृ',
			'◌ु',
			'◌ू',
			'◌ि',
			'◌ी',
			'◌ो',
			'◌ा',
			'◌ः',
			'◌ँ',
			'◌ं',
			'◌्'
		];

		const combiningFaces = NEPALI_UNICODE_PHONETIC_FACES.filter((entry) => entry.face.isCombining);
		expect(combiningFaces).toHaveLength(expectedCombiningLabels.length);
		expect(combiningFaces.map((entry) => entry.face.label).sort()).toEqual(
			[...expectedCombiningLabels].sort()
		);

		let combinedAll = '';
		for (const entry of NEPALI_UNICODE_PHONETIC_FACES) {
			const { label, value, isCombining } = entry.face;
			// Emitted value must NEVER contain U+25CC and must be a single Unicode scalar
			expect(value.includes(DOTTED_CIRCLE)).toBe(false);
			expect(Array.from(value)).toHaveLength(1);

			if (isCombining) {
				expect(label.startsWith(DOTTED_CIRCLE)).toBe(true);
				expect(label).toBe(`${DOTTED_CIRCLE}${value}`);
			} else {
				expect(label.includes(DOTTED_CIRCLE)).toBe(false);
				expect(label).toBe(value);
			}

			combinedAll = appendPhoneticValue(combinedAll, value);
		}

		expect(combinedAll.includes(DOTTED_CIRCLE)).toBe(false);
		expect(inspectUnicodeCodePoints(combinedAll).some((cp) => cp.isDottedCircle)).toBe(false);

		// Defense-in-depth: even if U+25CC is passed into appendPhoneticValue, it is stripped
		expect(appendPhoneticValue('क', `${DOTTED_CIRCLE}\u093E`)).toBe('का');
		expect(appendPhoneticValue('क', `${DOTTED_CIRCLE}\u093E`).includes(DOTTED_CIRCLE)).toBe(false);
	});

	it('composes all 15 representative Nepali words with exact NFC Unicode code points', () => {
		const expectedWords: Array<{ word: string; codePoints: string[] }> = [
			{
				word: 'हाम्रो',
				codePoints: ['U+0939', 'U+093E', 'U+092E', 'U+094D', 'U+0930', 'U+094B']
			},
			{
				word: 'नेपाली',
				codePoints: ['U+0928', 'U+0947', 'U+092A', 'U+093E', 'U+0932', 'U+0940']
			},
			{
				word: 'अक्षर',
				codePoints: ['U+0905', 'U+0915', 'U+094D', 'U+0937', 'U+0930']
			},
			{
				word: 'काठमाडौं',
				codePoints: [
					'U+0915',
					'U+093E',
					'U+0920',
					'U+092E',
					'U+093E',
					'U+0921',
					'U+094C',
					'U+0902'
				]
			},
			{
				word: 'संविधान',
				codePoints: ['U+0938', 'U+0902', 'U+0935', 'U+093F', 'U+0927', 'U+093E', 'U+0928']
			},
			{
				word: 'संस्कृति',
				codePoints: [
					'U+0938',
					'U+0902',
					'U+0938',
					'U+094D',
					'U+0915',
					'U+0943',
					'U+0924',
					'U+093F'
				]
			},
			{
				word: 'विद्यालय',
				codePoints: [
					'U+0935',
					'U+093F',
					'U+0926',
					'U+094D',
					'U+092F',
					'U+093E',
					'U+0932',
					'U+092F'
				]
			},
			{
				word: 'श्रद्धा',
				codePoints: ['U+0936', 'U+094D', 'U+0930', 'U+0926', 'U+094D', 'U+0927', 'U+093E']
			},
			{
				word: 'दृष्टि',
				codePoints: ['U+0926', 'U+0943', 'U+0937', 'U+094D', 'U+091F', 'U+093F']
			},
			{
				word: 'ज्ञान',
				codePoints: ['U+091C', 'U+094D', 'U+091E', 'U+093E', 'U+0928']
			},
			{
				word: 'क्षेत्र',
				codePoints: ['U+0915', 'U+094D', 'U+0937', 'U+0947', 'U+0924', 'U+094D', 'U+0930']
			},
			{
				word: 'राष्ट्र',
				codePoints: ['U+0930', 'U+093E', 'U+0937', 'U+094D', 'U+091F', 'U+094D', 'U+0930']
			},
			{
				word: 'कृष्ण',
				codePoints: ['U+0915', 'U+0943', 'U+0937', 'U+094D', 'U+0923']
			},
			{
				word: 'विश्वविद्यालय',
				codePoints: [
					'U+0935',
					'U+093F',
					'U+0936',
					'U+094D',
					'U+0935',
					'U+0935',
					'U+093F',
					'U+0926',
					'U+094D',
					'U+092F',
					'U+093E',
					'U+0932',
					'U+092F'
				]
			},
			{
				word: 'चन्द्रबिन्दु',
				codePoints: [
					'U+091A',
					'U+0928',
					'U+094D',
					'U+0926',
					'U+094D',
					'U+0930',
					'U+092C',
					'U+093F',
					'U+0928',
					'U+094D',
					'U+0926',
					'U+0941'
				]
			}
		];

		for (const item of expectedWords) {
			const steps = decomposeWordToKeystrokes(item.word);
			const composed = composePhoneticKeystrokes(steps);

			expect(composed).toBe(item.word);
			expect(composed).toBe(item.word.normalize('NFC'));
			expect(composed.includes(DOTTED_CIRCLE)).toBe(false);

			const inspected = inspectUnicodeCodePoints(composed);
			expect(inspected.map((entry) => entry.hex)).toEqual(item.codePoints);
			expect(inspected.some((entry) => entry.isDottedCircle)).toBe(false);
		}
	});

	it('composes candrabindu, visarga, om, double danda, and rare Shift letters cleanly', () => {
		for (const word of ['काठमाडौँ', 'अतः', 'ॐ', 'ऋषि', 'सङ्ग', 'ढङ्ग', 'झण्डा', 'ऐना', 'औषधि']) {
			const steps = decomposeWordToKeystrokes(word);
			const composed = composePhoneticKeystrokes(steps);
			expect(composed).toBe(word.normalize('NFC'));
			expect(composed.includes(DOTTED_CIRCLE)).toBe(false);
		}
	});

	it('protects against accidental double virama and deletes one Unicode code point at a time', () => {
		const withVirama = appendPhoneticValue('क', DEVANAGARI_VIRAMA);
		expect(withVirama).toBe('क्');
		expect(appendPhoneticValue(withVirama, DEVANAGARI_VIRAMA)).toBe('क्');

		expect(backspaceCodePoint('हाम्रो')).toBe('हाम्र');
		expect(backspaceCodePoint('हाम्र')).toBe('हाम्');
		expect(backspaceCodePoint('हाम्')).toBe('हाम');
		expect(backspaceCodePoint('हा')).toBe('ह');
		expect(backspaceCodePoint('ह')).toBe('');
		expect(backspaceCodePoint('')).toBe('');
	});

	it('provides 6 beginner practice words and all 6 bilingual layout comparison entries', () => {
		expect(PRACTICE_WORDS.map((w) => w.word)).toEqual([
			'हाम्रो',
			'नेपाली',
			'अक्षर',
			'काठमाडौं',
			'विद्यालय',
			'संविधान'
		]);

		for (const practice of PRACTICE_WORDS) {
			expect(composePhoneticKeystrokes(practice.steps)).toBe(practice.word);
		}

		expect(AKSHAR_LAYOUT_COMPARISON.map((item) => item.id)).toEqual([
			'nepali_bakaman',
			'nepali_bakaman_preeti',
			'nepali_romanized',
			'nepali_unicode_phonetic',
			'nepali_alphabet',
			'qwerty'
		]);

		const nepaliLayouts = AKSHAR_LAYOUT_COMPARISON.filter((item) => item.id !== 'qwerty');
		expect(nepaliLayouts).toHaveLength(5);
		expect(nepaliLayouts.every((item) => item.outputUnicodeDevanagari)).toBe(true);
	});
});
