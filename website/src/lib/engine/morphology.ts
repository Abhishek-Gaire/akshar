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
 * Clean-room Nepali morphological suffix decomposer for Akshar's browser playground.
 *
 * Handles:
 * 1. Nominal vibhakti & plural suffixes (e.g. kathmanduko -> काठमाडौँको, nepalbata -> नेपालबाट,
 *    sathiharulai -> साथीहरूलाई, pokharama -> पोखरामा, gharma -> घरमा, ramle -> रामले).
 * 2. Productive Nepali verb inflections (e.g. garnuhos -> गर्नुहोस्, padhdai -> पढ्दै,
 *    khayeko -> खाएको, lekhdai -> लेख्दै, padhxa -> पढ्छ, milxa -> मिल्छ).
 */

import { generatePhoneticCandidates } from './lattice';
import { ENGLISH_CODE_SWITCH_WORDS, type NepaliLexicon } from './lexicon';
import { VIRAMA, ZWJ, normalizeDevanagari } from './phonetics';

export interface MorphologicalCandidate {
	text: string;
	score: number;
	kind: 'nominal' | 'verb';
}

interface SuffixRule {
	roman: string;
	devanagari: string;
	minStemLen: number;
}

const NOMINAL_SUFFIXES: SuffixRule[] = [
	// Compound plural + vibhakti (longest first)
	{ roman: 'harulaai', devanagari: 'हरूलाई', minStemLen: 3 },
	{ roman: 'harulai', devanagari: 'हरूलाई', minStemLen: 3 },
	{ roman: 'harubaata', devanagari: 'हरूबाट', minStemLen: 3 },
	{ roman: 'harubata', devanagari: 'हरूबाट', minStemLen: 3 },
	{ roman: 'harusanga', devanagari: 'हरूसँग', minStemLen: 3 },
	{ roman: 'harusamma', devanagari: 'हरूसम्म', minStemLen: 3 },
	{ roman: 'harudekhi', devanagari: 'हरूदेखि', minStemLen: 3 },
	{ roman: 'harusita', devanagari: 'हरूसित', minStemLen: 3 },
	{ roman: 'harutira', devanagari: 'हरूतिर', minStemLen: 3 },
	{ roman: 'harumaa', devanagari: 'हरूमा', minStemLen: 3 },
	{ roman: 'harukaa', devanagari: 'हरूका', minStemLen: 3 },
	{ roman: 'harukii', devanagari: 'हरूकी', minStemLen: 3 },
	{ roman: 'haruko', devanagari: 'हरूको', minStemLen: 3 },
	{ roman: 'haruka', devanagari: 'हरूका', minStemLen: 3 },
	{ roman: 'haruki', devanagari: 'हरूकी', minStemLen: 3 },
	{ roman: 'haruma', devanagari: 'हरूमा', minStemLen: 3 },
	{ roman: 'harule', devanagari: 'हरूले', minStemLen: 3 },
	// Simple plural
	{ roman: 'haru', devanagari: 'हरू', minStemLen: 3 },
	// Postpositions & vibhakti case markers
	{ roman: 'baahira', devanagari: 'बाहिर', minStemLen: 3 },
	{ roman: 'bahira', devanagari: 'बाहिर', minStemLen: 3 },
	{ roman: 'bhitra', devanagari: 'भित्र', minStemLen: 3 },
	{ roman: 'maathi', devanagari: 'माथि', minStemLen: 3 },
	{ roman: 'mathi', devanagari: 'माथि', minStemLen: 3 },
	{ roman: 'pachhi', devanagari: 'पछि', minStemLen: 3 },
	{ roman: 'pachi', devanagari: 'पछि', minStemLen: 3 },
	{ roman: 'paxi', devanagari: 'पछि', minStemLen: 3 },
	{ roman: 'baata', devanagari: 'बाट', minStemLen: 3 },
	{ roman: 'bata', devanagari: 'बाट', minStemLen: 3 },
	{ roman: 'sanga', devanagari: 'सँग', minStemLen: 3 },
	{ roman: 'samma', devanagari: 'सम्म', minStemLen: 3 },
	{ roman: 'dekhi', devanagari: 'देखि', minStemLen: 3 },
	{ roman: 'sita', devanagari: 'सित', minStemLen: 3 },
	{ roman: 'tira', devanagari: 'तिर', minStemLen: 3 },
	{ roman: 'laai', devanagari: 'लाई', minStemLen: 3 },
	{ roman: 'lai', devanagari: 'लाई', minStemLen: 3 },
	{ roman: 'maa', devanagari: 'मा', minStemLen: 3 },
	{ roman: 'kaa', devanagari: 'का', minStemLen: 3 },
	{ roman: 'kii', devanagari: 'की', minStemLen: 3 },
	{ roman: 'ko', devanagari: 'को', minStemLen: 3 },
	{ roman: 'ka', devanagari: 'का', minStemLen: 3 },
	{ roman: 'ki', devanagari: 'की', minStemLen: 3 },
	{ roman: 'ma', devanagari: 'मा', minStemLen: 3 },
	{ roman: 'le', devanagari: 'ले', minStemLen: 3 }
];

const NON_NOMINAL_STEMS: ReadonlySet<string> = new Set([
	'छ',
	'छु',
	'छन्',
	'छौ',
	'छौं',
	'छैन',
	'छैनन्',
	'हो',
	'होइन',
	'र',
	'त',
	'कि',
	'पो',
	'नै',
	'पनि',
	'तर',
	'अनि',
	'वा',
	'के',
	'को',
	'कुन',
	'किन',
	'म',
	'केही'
]);

interface ConsonantVerbStem {
	romanStems: string[];
	base: string;
	frequency: number;
	ryoForm?: string;
}

const CONSONANT_VERB_STEMS: ConsonantVerbStem[] = [
	{ romanStems: ['gar'], base: 'गर', frequency: 820, ryoForm: `गर्${ZWJ}यो` },
	{ romanStems: ['padh'], base: 'पढ', frequency: 740 },
	{ romanStems: ['lekh'], base: 'लेख', frequency: 730 },
	{ romanStems: ['her'], base: 'हेर', frequency: 720, ryoForm: `हेर्${ZWJ}यो` },
	{ romanStems: ['bas'], base: 'बस', frequency: 720 },
	{ romanStems: ['bol'], base: 'बोल', frequency: 700 },
	{ romanStems: ['bujh'], base: 'बुझ', frequency: 700 },
	{ romanStems: ['bhet', 'vet'], base: 'भेट', frequency: 680 },
	{ romanStems: ['bhan', 'van'], base: 'भन', frequency: 740 },
	{ romanStems: ['sak'], base: 'सक', frequency: 760 },
	{ romanStems: ['lag', 'laag'], base: 'लाग', frequency: 750 },
	{ romanStems: ['mil'], base: 'मिल', frequency: 740 },
	{ romanStems: ['par'], base: 'पर', frequency: 760, ryoForm: `पर्${ZWJ}यो` },
	{ romanStems: ['dekh'], base: 'देख', frequency: 700 },
	{ romanStems: ['sun'], base: 'सुन', frequency: 690 },
	{ romanStems: ['khel'], base: 'खेल', frequency: 690 },
	{ romanStems: ['rakh', 'raakh'], base: 'राख', frequency: 690 },
	{ romanStems: ['chal'], base: 'चल', frequency: 680 },
	{ romanStems: ['pug'], base: 'पुग', frequency: 680 },
	{ romanStems: ['soch'], base: 'सोच', frequency: 660 },
	{ romanStems: ['sik'], base: 'सिक', frequency: 650 },
	{ romanStems: ['kin'], base: 'किन', frequency: 640 },
	{ romanStems: ['bech'], base: 'बेच', frequency: 640 },
	{ romanStems: ['khol'], base: 'खोल', frequency: 640 },
	{ romanStems: ['ban'], base: 'बन', frequency: 640 }
];

interface VerbSuffixSpec {
	roman: string;
	mode: 'halanta' | 'vowel' | 'ryo';
	devanagari: string;
}

const CONSONANT_VERB_SUFFIXES: VerbSuffixSpec[] = [
	{ roman: 'nuhunchha', mode: 'halanta', devanagari: 'नुहुन्छ' },
	{ roman: 'nuhuncha', mode: 'halanta', devanagari: 'नुहुन्छ' },
	{ roman: 'nuhunxa', mode: 'halanta', devanagari: 'नुहुन्छ' },
	{ roman: 'nuparchha', mode: 'halanta', devanagari: 'नुपर्छ' },
	{ roman: 'nuparcha', mode: 'halanta', devanagari: 'नुपर्छ' },
	{ roman: 'nuparxa', mode: 'halanta', devanagari: 'नुपर्छ' },
	{ roman: 'idinuhos', mode: 'vowel', devanagari: '\u093Fदिनुहोस्' },
	{ roman: 'nubhayo', mode: 'halanta', devanagari: 'नुभयो' },
	{ roman: 'nuvayo', mode: 'halanta', devanagari: 'नुभयो' },
	{ roman: 'nuhosh', mode: 'halanta', devanagari: 'नुहोस्' },
	{ roman: 'nuhos', mode: 'halanta', devanagari: 'नुहोस्' },
	{ roman: 'idinu', mode: 'vowel', devanagari: '\u093Fदिनु' },
	{ roman: 'dainan', mode: 'halanta', devanagari: 'दैनन्' },
	{ roman: 'daina', mode: 'halanta', devanagari: 'दैन' },
	{ roman: 'chhaun', mode: 'halanta', devanagari: 'छौं' },
	{ roman: 'chaun', mode: 'halanta', devanagari: 'छौं' },
	{ roman: 'xaun', mode: 'halanta', devanagari: 'छौं' },
	{ roman: 'chhan', mode: 'halanta', devanagari: 'छन्' },
	{ roman: 'chhau', mode: 'halanta', devanagari: 'छौ' },
	{ roman: 'chha', mode: 'halanta', devanagari: 'छ' },
	{ roman: 'chhu', mode: 'halanta', devanagari: 'छु' },
	{ roman: 'chan', mode: 'halanta', devanagari: 'छन्' },
	{ roman: 'chau', mode: 'halanta', devanagari: 'छौ' },
	{ roman: 'xan', mode: 'halanta', devanagari: 'छन्' },
	{ roman: 'xau', mode: 'halanta', devanagari: 'छौ' },
	{ roman: 'cha', mode: 'halanta', devanagari: 'छ' },
	{ roman: 'chu', mode: 'halanta', devanagari: 'छु' },
	{ roman: 'xa', mode: 'halanta', devanagari: 'छ' },
	{ roman: 'xu', mode: 'halanta', devanagari: 'छु' },
	{ roman: 'dai', mode: 'halanta', devanagari: 'दै' },
	{ roman: 'dina', mode: 'halanta', devanagari: 'दिन' },
	{ roman: 'yeko', mode: 'vowel', devanagari: '\u0947को' },
	{ roman: 'eko', mode: 'vowel', devanagari: '\u0947को' },
	{ roman: 'yera', mode: 'vowel', devanagari: '\u0947र' },
	{ roman: 'era', mode: 'vowel', devanagari: '\u0947र' },
	{ roman: 'yo', mode: 'ryo', devanagari: 'यो' },
	{ roman: 'nu', mode: 'halanta', devanagari: 'नु' },
	{ roman: 'ne', mode: 'halanta', devanagari: 'ने' },
	{ roman: 'na', mode: 'halanta', devanagari: 'न' }
];

interface VowelVerbStem {
	romanStems: string[];
	base: string;
	frequency: number;
	suffixes: Array<[string, string]>;
}

const STANDARD_OPEN_SUFFIXES: Array<[string, string]> = [
	['nuhosh', 'नुहोस्'],
	['nuhos', 'नुहोस्'],
	['nubhayo', 'नुभयो'],
	['nuvayo', 'नुभयो'],
	['nuparchha', 'नुपर्छ'],
	['nuparcha', 'नुपर्छ'],
	['nuparxa', 'नुपर्छ'],
	['nchhaun', 'न्छौं'],
	['nchaun', 'न्छौं'],
	['nxaun', 'न्छौं'],
	['nchhan', 'न्छन्'],
	['nchan', 'न्छन्'],
	['nxan', 'न्छन्'],
	['nchhau', 'न्छौ'],
	['nchau', 'न्छौ'],
	['nxau', 'न्छौ'],
	['nchhu', 'न्छु'],
	['nchha', 'न्छ'],
	['nchu', 'न्छु'],
	['ncha', 'न्छ'],
	['nxu', 'न्छु'],
	['nxa', 'न्छ'],
	['ndai', 'ँदै'],
	['dai', 'ँदै'],
	['yeko', 'एको'],
	['eko', 'एको'],
	['yera', 'एर'],
	['era', 'एर'],
	['yen', 'एँ'],
	['en', 'एँ'],
	['ye', 'ए'],
	['yo', 'यो'],
	['nu', 'नु'],
	['ne', 'ने'],
	['na', 'न']
];

const U_INSERT_OPEN_SUFFIXES: Array<[string, string]> = [
	['unuhosh', 'उनुहोस्'],
	['unuhos', 'उनुहोस्'],
	['unubhayo', 'उनुभयो'],
	['unuvayo', 'उनुभयो'],
	['unchha', 'उँछ'],
	['unchhu', 'उँछु'],
	['uncha', 'उँछ'],
	['unchu', 'उँछु'],
	['uchha', 'उँछ'],
	['uchhu', 'उँछु'],
	['ucha', 'उँछ'],
	['uchu', 'उँछु'],
	['unxa', 'उँछ'],
	['unxu', 'उँछु'],
	['uxa', 'उँछ'],
	['uxu', 'उँछु'],
	['undai', 'उँदै'],
	['udai', 'उँदै'],
	['yeko', 'एको'],
	['eko', 'एको'],
	['yera', 'एर'],
	['era', 'एर'],
	['yen', 'एँ'],
	['en', 'एँ'],
	['ye', 'ए'],
	['yo', 'यो'],
	['unu', 'उनु'],
	['une', 'उने'],
	['una', 'उन']
];

const VOWEL_VERB_STEMS: VowelVerbStem[] = [
	{ romanStems: ['kha', 'khaa'], base: 'खा', frequency: 760, suffixes: STANDARD_OPEN_SUFFIXES },
	{ romanStems: ['ja', 'jaa'], base: 'जा', frequency: 760, suffixes: STANDARD_OPEN_SUFFIXES },
	{ romanStems: ['di'], base: 'दि', frequency: 730, suffixes: STANDARD_OPEN_SUFFIXES },
	{ romanStems: ['li'], base: 'लि', frequency: 700, suffixes: STANDARD_OPEN_SUFFIXES },
	{ romanStems: ['aa', 'a'], base: 'आ', frequency: 750, suffixes: U_INSERT_OPEN_SUFFIXES },
	{ romanStems: ['pi'], base: 'पि', frequency: 720, suffixes: U_INSERT_OPEN_SUFFIXES },
	{ romanStems: ['bana', 'banaa'], base: 'बना', frequency: 680, suffixes: U_INSERT_OPEN_SUFFIXES },
	{ romanStems: ['patha', 'pathaa'], base: 'पठा', frequency: 660, suffixes: U_INSERT_OPEN_SUFFIXES },
	{
		romanStems: ['ga'],
		base: 'ग',
		frequency: 720,
		suffixes: [
			['yeko', 'एको'],
			['eko', 'एको'],
			['yera', 'एर'],
			['era', 'एर'],
			['yen', 'एँ'],
			['en', 'एँ'],
			['ye', 'ए'],
			['yo', 'यो']
		]
	},
	{
		romanStems: ['bha', 'va'],
		base: 'भ',
		frequency: 760,
		suffixes: [
			['yeko', 'एको'],
			['eko', 'एको'],
			['yera', 'एर'],
			['era', 'एर'],
			['yena', 'एन'],
			['ena', 'एन'],
			['ye', 'ए'],
			['yo', 'यो']
		]
	}
];

function frequencyNorm(frequency: number): number {
	return Math.log(1 + Math.max(0, frequency)) / Math.log(1001);
}

/**
 * Generates morphologically decomposed Nepali candidates (nominal vibhakti + verb inflections)
 * for a lowercased Latin word.
 */
export function decomposeMorphology(
	lowerWord: string,
	lexicon: NepaliLexicon
): MorphologicalCandidate[] {
	if (lowerWord.length < 4 || !/^[a-z]+$/.test(lowerWord)) return [];

	const bestByWord = new Map<string, MorphologicalCandidate>();
	const offer = (text: string, score: number, kind: 'nominal' | 'verb') => {
		const normalized = normalizeDevanagari(text);
		const prev = bestByWord.get(normalized);
		if (!prev || score > prev.score) {
			bestByWord.set(normalized, { text: normalized, score, kind });
		}
	};

	// 1. Nominal vibhakti & plural decomposition
	for (const suffix of NOMINAL_SUFFIXES) {
		if (!lowerWord.endsWith(suffix.roman)) continue;
		const stem = lowerWord.slice(0, -suffix.roman.length);
		if (stem.length < suffix.minStemLen) continue;
		if (ENGLISH_CODE_SWITCH_WORDS.has(stem)) continue;

		const stemMatches = lexicon
			.lookupRomanized(stem)
			.filter(
				(m) =>
					!NON_NOMINAL_STEMS.has(m.entry.word) &&
					(m.explicitAlias || m.autoExact || m.quality >= 0.94)
			);

		if (stemMatches.length > 0) {
			for (const m of stemMatches.slice(0, 3)) {
				const bonus = m.explicitAlias ? 0.2 : m.autoExact ? 0.15 : 0;
				const score = 5.15 + bonus + 0.85 * frequencyNorm(m.entry.frequency);
				offer(m.entry.word + suffix.devanagari, score, 'nominal');
			}
			// Stop after first matching suffix length group once we have strong lexicon stem matches
			break;
		}

		// Conservative OOV proper-noun fallback for longer stems (e.g. itahariko -> इटहरीको)
		if (stem.length >= 5) {
			const latticeStem = generatePhoneticCandidates(stem, 1)[0];
			if (latticeStem) {
				offer(latticeStem.text + suffix.devanagari, 3.25, 'nominal');
			}
		}
	}

	// 2. Consonant-ending verb stems + inflections
	for (const stem of CONSONANT_VERB_STEMS) {
		for (const romanStem of stem.romanStems) {
			if (!lowerWord.startsWith(romanStem)) continue;
			const rest = lowerWord.slice(romanStem.length);
			if (!rest) continue;

			const matched = CONSONANT_VERB_SUFFIXES.find((s) => s.roman === rest);
			if (!matched) continue;

			let form: string;
			if (matched.mode === 'ryo') {
				form = stem.ryoForm ?? `${stem.base}${VIRAMA}${matched.devanagari}`;
			} else if (matched.mode === 'halanta') {
				form = `${stem.base}${VIRAMA}${matched.devanagari}`;
			} else {
				form = `${stem.base}${matched.devanagari}`;
			}

			offer(form, 5.2 + 0.85 * frequencyNorm(stem.frequency), 'verb');
		}
	}

	// 3. Vowel-ending verb stems + inflections
	for (const stem of VOWEL_VERB_STEMS) {
		for (const romanStem of stem.romanStems) {
			if (!lowerWord.startsWith(romanStem)) continue;
			const rest = lowerWord.slice(romanStem.length);
			if (!rest) continue;

			const matched = stem.suffixes.find(([s]) => s === rest);
			if (!matched) continue;

			offer(`${stem.base}${matched[1]}`, 5.25 + 0.85 * frequencyNorm(stem.frequency), 'verb');
		}
	}

	return [...bestByWord.values()].sort((a, b) => b.score - a.score || a.text.localeCompare(b.text));
}
