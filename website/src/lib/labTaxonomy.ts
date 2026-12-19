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

import type { SentenceTag } from './server/types';

export interface DomainOption {
	value: SentenceTag;
	labelEn: string;
	labelNe: string;
	hintEn: string;
	hintNe: string;
}

export const LAB_DOMAIN_OPTIONS: DomainOption[] = [
	{
		value: 'everyday',
		labelEn: 'Everyday Nepali',
		labelNe: 'दैनिक नेपाली',
		hintEn: 'Standard daily usage across home, work, and education',
		hintNe: 'घर, काम र शिक्षामा दैनिक प्रयोग हुने सामान्य नेपाली'
	},
	{
		value: 'colloquial',
		labelEn: 'Colloquial / Chat',
		labelNe: 'बोलिचाली / च्याट',
		hintEn: 'Informal spoken Nepali and everyday chat style',
		hintNe: 'अनौपचारिक बोलिचाली र सन्देशमा प्रयोग हुने शैली'
	},
	{
		value: 'formal',
		labelEn: 'Formal / Literary',
		labelNe: 'औपचारिक / साहित्यिक',
		hintEn: 'Official notices, news, academic, or literary Nepali',
		hintNe: 'औपचारिक सूचना, समाचार, शैक्षिक वा साहित्यिक नेपाली'
	},
	{
		value: 'mixed_nepali_english',
		labelEn: 'Mixed Nepali-English',
		labelNe: 'मिश्रित नेपाली-अङ्ग्रेजी',
		hintEn: 'Natural code-switching keeping English words in Latin',
		hintNe: 'नेपाली र अङ्ग्रेजी शब्द सँगै प्रयोग हुने प्राकृतिक वाक्य'
	},
	{
		value: 'geography',
		labelEn: 'Geography & Places',
		labelNe: 'भूगोल र स्थाननाम',
		hintEn: 'Districts, cities, rivers, mountains, and local places of Nepal',
		hintNe: 'नेपालका जिल्ला, सहर, नदी, हिमाल र स्थानीय स्थाननाम'
	}
];

const ALL_DOMAIN_LABELS: Record<SentenceTag, { en: string; ne: string }> = {
	everyday: { en: 'Everyday', ne: 'दैनिक' },
	colloquial: { en: 'Colloquial', ne: 'बोलिचाली' },
	formal: { en: 'Formal', ne: 'औपचारिक' },
	mixed_nepali_english: { en: 'Mixed Nepali-English', ne: 'मिश्रित नेपाली-अङ्ग्रेजी' },
	geography: { en: 'Geography', ne: 'भूगोल / स्थान' },
	// Legacy tags preserved cleanly
	standard: { en: 'Standard Nepali', ne: 'मानक नेपाली' },
	'mixed-nepali-english': { en: 'Mixed Nepali-English', ne: 'मिश्रित नेपाली-अङ्ग्रेजी' },
	regional: { en: 'Regional', ne: 'क्षेत्रीय' },
	literary: { en: 'Literary', ne: 'साहित्यिक' }
};

export function domainTagLabel(tag: SentenceTag, locale: 'en' | 'ne' = 'en'): string {
	const entry = ALL_DOMAIN_LABELS[tag];
	if (!entry) return tag;
	return locale === 'ne' ? `${entry.ne} (${entry.en})` : `${entry.en} (${entry.ne})`;
}

export interface PosOption {
	value: string;
	labelEn: string;
	labelNe: string;
}

export const PART_OF_SPEECH_OPTIONS: PosOption[] = [
	{ value: '', labelEn: 'Select part of speech (optional)', labelNe: 'शब्द वर्ग छान्नुहोस् (ऐच्छिक)' },
	{ value: 'noun', labelEn: 'Noun', labelNe: 'नाम' },
	{ value: 'verb', labelEn: 'Verb', labelNe: 'क्रिया' },
	{ value: 'adjective', labelEn: 'Adjective', labelNe: 'विशेषण' },
	{ value: 'adverb', labelEn: 'Adverb', labelNe: 'क्रियाविशेषण' },
	{ value: 'pronoun', labelEn: 'Pronoun', labelNe: 'सर्वनाम' },
	{ value: 'postposition', labelEn: 'Postposition / Particle', labelNe: 'विभक्ति / निपात' },
	{ value: 'proper_noun', labelEn: 'Proper Noun / Place', labelNe: 'व्यक्तिवाचक / स्थाननाम' },
	{ value: 'phrase', labelEn: 'Phrase / Idiom', labelNe: 'वाक्यांश / उखान' }
];

export function formatMeaningPos(pos: string, meaning: string): string | null {
	const cleanPos = pos.trim();
	const cleanMeaning = meaning.trim();
	if (cleanPos && cleanMeaning) return `${cleanPos} - ${cleanMeaning}`;
	if (cleanPos) return cleanPos;
	if (cleanMeaning) return cleanMeaning;
	return null;
}

export interface DevanagariHelperGroup {
	id: string;
	labelEn: string;
	labelNe: string;
	chars: Array<{ char: string; title: string }>;
}

export const DEVANAGARI_HELPER_GROUPS: DevanagariHelperGroup[] = [
	{
		id: 'signs',
		labelEn: 'Marks & Joiners',
		labelNe: 'मात्रा र चिह्न',
		chars: [
			{ char: 'ँ', title: 'Chandrabindu (चन्द्रबिन्दु)' },
			{ char: 'ं', title: 'Anusvara / Shirbindu (अनुस्वार)' },
			{ char: '्', title: 'Halanta / Virama (हलन्त)' },
			{ char: 'ः', title: 'Visarga (विसर्ग)' },
			{ char: '।', title: 'Purna Biram / Danda (पूर्णविराम)' }
		]
	},
	{
		id: 'letters',
		labelEn: 'Conjuncts & Special Letters',
		labelNe: 'संयुक्त र विशेष अक्षर',
		chars: [
			{ char: 'क्ष', title: 'Ksha (क्ष)' },
			{ char: 'त्र', title: 'Tra (त्र)' },
			{ char: 'ज्ञ', title: 'Gya (ज्ञ)' },
			{ char: 'ऋ', title: 'Ri vowel (ऋ)' },
			{ char: 'ङ', title: 'Nga (ङ)' },
			{ char: 'ञ', title: 'Nya (ञ)' },
			{ char: 'ण', title: 'Retroflex Na (ण)' },
			{ char: 'श', title: 'Palatal Sha (श)' },
			{ char: 'ष', title: 'Retroflex Sha (ष)' },
			{ char: 'ळ', title: 'Retroflex La (ळ)' }
		]
	},
	{
		id: 'digits',
		labelEn: 'Nepali Digits',
		labelNe: 'नेपाली अङ्क',
		chars: [
			{ char: '०', title: '0 (शून्य)' },
			{ char: '१', title: '1 (एक)' },
			{ char: '२', title: '2 (दुई)' },
			{ char: '३', title: '3 (तीन)' },
			{ char: '४', title: '4 (चार)' },
			{ char: '५', title: '5 (पाँच)' },
			{ char: '६', title: '6 (छ)' },
			{ char: '७', title: '7 (सात)' },
			{ char: '८', title: '8 (आठ)' },
			{ char: '९', title: '9 (नौ)' }
		]
	}
];
