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
 * Clean-room rule-based phonetic syllable lattice for unseen Romanized Nepali words.
 * Uses beam search over weighted consonant/vowel Devanagari alternatives.
 */

import { VIRAMA, VOWEL_SIGN_VOCALIC_R, normalizeDevanagari } from './phonetics';

export interface LatticeCandidate {
	text: string;
	logScore: number;
}

interface Option {
	text: string;
	logWeight: number;
}

interface ConsUnit {
	kind: 'cons';
	latin: string;
	options: Option[];
	nasalModifiers: Option[];
}

interface VowUnit {
	kind: 'vow';
	latin: string;
	matra: Option[];
	independent: Option[];
}

type LatticeUnit = ConsUnit | VowUnit;

interface BeamState {
	text: string;
	score: number;
	pendingConsonant: boolean;
	skipNext: boolean;
}

const BEAM_WIDTH = 44;
const LOG_SCHWA_BETWEEN = Math.log(0.42);
const LOG_FINAL_HALANTA = Math.log(0.18);

const VOWEL_PATTERNS = [
	'aai',
	'aau',
	'aa',
	'ai',
	'au',
	'ee',
	'ii',
	'oo',
	'uu',
	'ei',
	'ou',
	'a',
	'i',
	'u',
	'e',
	'o'
];

const CONSONANT_PATTERNS = [
	'ksh',
	'chh',
	'shr',
	'kx',
	'kh',
	'gh',
	'ch',
	'jh',
	'th',
	'dh',
	'ph',
	'bh',
	'sh',
	'gy',
	'jn',
	'k',
	'g',
	'c',
	'j',
	't',
	'd',
	'n',
	'p',
	'f',
	'b',
	'm',
	'y',
	'r',
	'l',
	'v',
	'w',
	's',
	'h',
	'x',
	'q',
	'z'
];

function opts(...pairs: Array<[string, number]>): Option[] {
	return pairs.map(([text, weight]) => ({ text, logWeight: Math.log(weight) }));
}

function nasal(anusvara: number, chandrabindu: number): Option[] {
	return opts(['\u0902', anusvara], ['\u0901', chandrabindu]);
}

function isVowelStart(s: string, i: number): boolean {
	if (i >= s.length) return false;
	return 'aeiou'.includes(s[i]);
}

function vocalicRWeight(consonant: string | undefined): number {
	switch (consonant) {
		case '\u0915':
		case '\u092E':
			return 0.95;
		case '\u0926':
		case '\u0917':
		case '\u0939':
		case '\u0927':
			return 0.9;
		case '\u0928':
		case '\u0935':
		case '\u092C':
			return 0.75;
		case '\u0938':
		case '\u0936':
		case '\u092A':
			return 0.6;
		case '\u0924':
			return 0.35;
		default:
			return 0.5;
	}
}

function vowelUnit(v: string, isFinal: boolean): VowUnit {
	switch (v) {
		case 'a':
			return isFinal
				? {
						kind: 'vow',
						latin: v,
						matra: opts(['', 0.65], ['\u093E', 0.6]),
						independent: opts(['\u0905', 0.8], ['\u0906', 0.5])
					}
				: {
						kind: 'vow',
						latin: v,
						matra: opts(['', 0.8], ['\u093E', 0.55]),
						independent: opts(['\u0905', 0.8], ['\u0906', 0.5])
					};
		case 'aa':
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['\u093E', 1.0]),
				independent: opts(['\u0906', 1.0])
			};
		case 'ai':
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['\u0948', 0.75], ['\u093E\u0908', 0.55], ['\u093E\u0907', 0.35]),
				independent: opts(['\u0910', 0.75], ['\u0906\u0908', 0.5])
			};
		case 'aai':
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['\u093E\u0908', 0.8], ['\u093E\u0907', 0.5]),
				independent: opts(['\u0906\u0908', 0.8], ['\u0906\u0907', 0.5])
			};
		case 'au':
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['\u094C', 0.75], ['\u093E\u0909', 0.55]),
				independent: opts(['\u0914', 0.75], ['\u0906\u0909', 0.5])
			};
		case 'aau':
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['\u093E\u0909', 0.9], ['\u094C', 0.3]),
				independent: opts(['\u0906\u0909', 0.9])
			};
		case 'i':
			return isFinal
				? {
						kind: 'vow',
						latin: v,
						matra: opts(['\u0940', 0.75], ['\u093F', 0.7]),
						independent: opts(['\u0907', 0.8], ['\u0908', 0.6])
					}
				: {
						kind: 'vow',
						latin: v,
						matra: opts(['\u093F', 0.8], ['\u0940', 0.55]),
						independent: opts(['\u0907', 0.8], ['\u0908', 0.5])
					};
		case 'ee':
		case 'ii':
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['\u0940', 1.0]),
				independent: opts(['\u0908', 1.0])
			};
		case 'u':
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['\u0941', 0.8], ['\u0942', 0.5]),
				independent: opts(['\u0909', 0.8], ['\u090A', 0.45])
			};
		case 'oo':
		case 'uu':
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['\u0942', 1.0]),
				independent: opts(['\u090A', 1.0])
			};
		case 'e':
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['\u0947', 1.0]),
				independent: opts(['\u090F', 1.0])
			};
		case 'ei':
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['\u0948', 0.6], ['\u0947\u0908', 0.4]),
				independent: opts(['\u0910', 0.6], ['\u090F\u0908', 0.4])
			};
		case 'o':
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['\u094B', 1.0]),
				independent: opts(['\u0913', 1.0])
			};
		case 'ou':
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['\u094C', 0.8], ['\u094B\u0909', 0.3]),
				independent: opts(['\u0914', 0.8])
			};
		default:
			return {
				kind: 'vow',
				latin: v,
				matra: opts(['', 1.0]),
				independent: opts(['', 1.0])
			};
	}
}

function consonantUnit(p: string, s: string, end: number, prevIsVowel: boolean): ConsUnit {
	const nextIsConsonant = end < s.length && !isVowelStart(s, end);
	const atEnd = end >= s.length;
	const nextChunk = end < s.length ? s.slice(end, Math.min(end + 3, s.length)) : '';

	let options: Option[] = [];
	switch (p) {
		case 'ksh':
			options = opts(['\u0915\u094D\u0937', 1.0]);
			break;
		case 'kx':
			options = opts(['\u0915\u094D\u0937', 0.92], ['\u0915\u094D\u091B', 0.35]);
			break;
		case 'chh':
			options = opts(['\u091B', 1.0]);
			break;
		case 'shr':
			options = opts(['\u0936\u094D\u0930', 1.0], ['\u0938\u094D\u0930', 0.3]);
			break;
		case 'kh':
			options = opts(['\u0916', 1.0]);
			break;
		case 'gh':
			options = opts(['\u0918', 1.0]);
			break;
		case 'ch':
			options = opts(['\u091A', 0.85], ['\u091B', 0.6]);
			break;
		case 'jh':
			options = opts(['\u091D', 1.0]);
			break;
		case 'th':
			options = opts(['\u0925', 0.8], ['\u0920', 0.6]);
			break;
		case 'dh':
			options = opts(['\u0927', 0.8], ['\u0922', 0.5]);
			break;
		case 'ph':
			options = opts(['\u092B', 1.0]);
			break;
		case 'bh':
			options = opts(['\u092D', 1.0]);
			break;
		case 'sh':
			options = opts(['\u0936', 0.8], ['\u0937', 0.6], ['\u0938', 0.3]);
			break;
		case 'gy':
		case 'jn':
			options = opts(['\u091C\u094D\u091E', 0.85], ['\u0917\u094D\u092F', 0.45]);
			break;
		case 'k':
			options = opts(['\u0915', 1.0]);
			break;
		case 'g':
			options = opts(['\u0917', 1.0]);
			break;
		case 'c':
			options = opts(['\u091A', 0.7], ['\u091B', 0.4], ['\u0915', 0.3]);
			break;
		case 'j':
			options = opts(['\u091C', 1.0]);
			break;
		case 't':
			options = opts(['\u0924', 0.8], ['\u091F', 0.6]);
			break;
		case 'd':
			options = opts(['\u0926', 0.8], ['\u0921', 0.6]);
			break;
		case 'n':
			if (nextChunk.startsWith('k') || nextChunk.startsWith('g')) {
				options = opts(['\u0919', 0.75], ['\u0928', 0.45]);
			} else if (nextChunk.startsWith('c') || nextChunk.startsWith('j')) {
				options = opts(['\u0928', 0.7], ['\u091E', 0.5]);
			} else if (atEnd || nextIsConsonant) {
				options = opts(['\u0928', 1.0]);
			} else {
				options = opts(['\u0928', 1.0], ['\u0923', 0.15]);
			}
			break;
		case 'p':
			options = opts(['\u092A', 1.0]);
			break;
		case 'f':
			options = opts(['\u092B', 1.0]);
			break;
		case 'b':
			options = opts(['\u092C', 0.9], ['\u0935', 0.4]);
			break;
		case 'm':
			options = opts(['\u092E', 1.0]);
			break;
		case 'y':
			options = opts(['\u092F', 1.0]);
			break;
		case 'r':
			options = opts(['\u0930', 1.0]);
			break;
		case 'l':
			options = opts(['\u0932', 1.0]);
			break;
		case 'v':
		case 'w':
			options = opts(['\u0935', 1.0]);
			break;
		case 's':
			options = opts(['\u0938', 0.9], ['\u0936', 0.4], ['\u0937', 0.25]);
			break;
		case 'h':
			options = opts(['\u0939', 1.0]);
			break;
		case 'x':
			options = opts(['\u091B', 0.78], ['\u0915\u094D\u0937', 0.68], ['\u0915\u094D\u0938', 0.22]);
			break;
		case 'q':
			options = opts(['\u0915', 1.0]);
			break;
		case 'z':
			options = opts(['\u091C', 1.0]);
			break;
		default:
			options = [];
	}

	let nasalModifiers: Option[] = [];
	if ((p === 'n' || p === 'm') && prevIsVowel && nextIsConsonant) {
		nasalModifiers = nasal(0.5, 0.3);
	} else if (p === 'n' && prevIsVowel && atEnd) {
		nasalModifiers = nasal(0.3, 0.2);
	}

	return { kind: 'cons', latin: p, options, nasalModifiers };
}

function tokenize(input: string): LatticeUnit[] {
	const s = input.toLowerCase().replace(/[^a-z]/g, '');
	const units: LatticeUnit[] = [];
	let i = 0;

	while (i < s.length) {
		const vowel = VOWEL_PATTERNS.find((p) => s.startsWith(p, i));
		if (vowel) {
			const isFinal = i + vowel.length === s.length;
			units.push(vowelUnit(vowel, isFinal));
			i += vowel.length;
			continue;
		}

		let pattern = CONSONANT_PATTERNS.find((p) => s.startsWith(p, i)) ?? s.slice(i, i + 1);
		if ((pattern === 'gy' || pattern === 'jn') && !isVowelStart(s, i + 2)) {
			pattern = pattern.slice(0, 1);
		}

		const end = i + pattern.length;
		if (pattern === 'n' && end < s.length && s[end] === 'g' && end + 1 === s.length) {
			units.push({
				kind: 'cons',
				latin: 'ng',
				options: opts(['\u0919', 0.9], ['\u0919\u094D\u0917', 0.3]),
				nasalModifiers: nasal(0.35, 0.2)
			});
			i = end + 1;
			continue;
		}

		const prevIsVowel = units.length > 0 && units[units.length - 1].kind === 'vow';
		units.push(consonantUnit(pattern, s, end, prevIsVowel));
		i = end;
	}

	return units;
}

function prune(states: BeamState[]): BeamState[] {
	const sorted = [...states].sort((a, b) => b.score - a.score);
	const seen = new Set<string>();
	const kept: BeamState[] = [];

	for (const state of sorted) {
		const key = `${state.text}|${state.pendingConsonant ? 'c' : 'v'}|${state.skipNext ? 's' : ''}`;
		if (seen.has(key)) continue;
		seen.add(key);
		kept.push(state);
		if (kept.length >= BEAM_WIDTH) break;
	}

	return kept;
}

export function generatePhoneticCandidates(latinWord: string, maxResults = 8): LatticeCandidate[] {
	const units = tokenize(latinWord);
	if (units.length === 0) return [];

	let beam: BeamState[] = [{ text: '', score: 0, pendingConsonant: false, skipNext: false }];

	for (let idx = 0; idx < units.length; idx += 1) {
		const unit = units[idx];
		const following = units[idx + 1];
		const next: BeamState[] = [];

		for (const state of beam) {
			if (state.skipNext) {
				next.push({
					text: state.text,
					score: state.score,
					pendingConsonant: false,
					skipNext: false
				});
				continue;
			}

			if (unit.kind === 'cons') {
				const vocalicR =
					unit.latin === 'r' &&
					state.pendingConsonant &&
					following?.kind === 'vow' &&
					following.latin === 'i';

				for (const o of unit.options) {
					if (state.pendingConsonant) {
						next.push({
							text: state.text + VIRAMA + o.text,
							score: state.score + o.logWeight,
							pendingConsonant: true,
							skipNext: false
						});
						next.push({
							text: state.text + o.text,
							score: state.score + o.logWeight + LOG_SCHWA_BETWEEN,
							pendingConsonant: true,
							skipNext: false
						});
					} else {
						next.push({
							text: state.text + o.text,
							score: state.score + o.logWeight,
							pendingConsonant: true,
							skipNext: false
						});
					}
				}

				if (vocalicR) {
					const weight = vocalicRWeight(state.text[state.text.length - 1]);
					next.push({
						text: state.text + VOWEL_SIGN_VOCALIC_R,
						score: state.score + Math.log(weight),
						pendingConsonant: false,
						skipNext: true
					});
				}

				if (!state.pendingConsonant && state.text.length > 0) {
					for (const mod of unit.nasalModifiers) {
						next.push({
							text: state.text + mod.text,
							score: state.score + mod.logWeight,
							pendingConsonant: false,
							skipNext: false
						});
					}
				}
			} else {
				const options = state.pendingConsonant ? unit.matra : unit.independent;
				for (const o of options) {
					next.push({
						text: state.text + o.text,
						score: state.score + o.logWeight,
						pendingConsonant: false,
						skipNext: false
					});
				}
			}
		}

		beam = prune(next);
	}

	const finals: BeamState[] = [];
	for (const state of beam) {
		finals.push(state);
		if (state.pendingConsonant) {
			finals.push({
				text: state.text + VIRAMA,
				score: state.score + LOG_FINAL_HALANTA,
				pendingConsonant: false,
				skipNext: false
			});
		}
	}

	finals.sort((a, b) => b.score - a.score);
	const best = new Map<string, number>();
	for (const state of finals) {
		if (!state.text) continue;
		const normalized = normalizeDevanagari(state.text);
		if (!best.has(normalized)) {
			best.set(normalized, state.score);
		}
	}

	return [...best.entries()].slice(0, maxResults).map(([text, logScore]) => ({ text, logScore }));
}
