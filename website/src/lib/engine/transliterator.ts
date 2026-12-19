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
 * Clean-room TypeScript implementation of Akshar's Romanized Nepali Transliteration Engine
 * for the interactive browser playground.
 */

import { generatePhoneticCandidates } from './lattice';
import { ENGLISH_CODE_SWITCH_WORDS, getDefaultLexicon, type NepaliLexicon } from './lexicon';
import { decomposeMorphology } from './morphology';
import { isBypassedToken, looseKey, normalizeDevanagari } from './phonetics';

export interface TransliterationCandidate {
	text: string;
	confidence: number;
	isAutoCommit: boolean;
	isVerbatim: boolean;
}

export interface TransliterateOptions {
	previousNepaliWord?: string | null;
	maxCandidates?: number;
	lexicon?: NepaliLexicon;
}

export interface SentenceTokenResult {
	raw: string;
	isWord: boolean;
	selected: string;
	candidates: TransliterationCandidate[];
}

export interface SentenceTransliterationResult {
	output: string;
	tokens: SentenceTokenResult[];
}

const VERBATIM_SCORE = 0.5;

function frequencyNorm(frequency: number): number {
	return Math.log(1 + Math.max(0, frequency)) / Math.log(1001);
}

function softmax(scores: number[]): number[] {
	if (scores.length === 0) return [];
	const max = Math.max(...scores);
	const exps = scores.map((s) => Math.exp(s - max));
	const sum = exps.reduce((acc, v) => acc + v, 0);
	return exps.map((v) => v / sum);
}

export function transliterateWord(
	romanizedWord: string,
	options: TransliterateOptions = {}
): TransliterationCandidate[] {
	const maxCandidates = options.maxCandidates ?? 5;
	const lexicon = options.lexicon ?? getDefaultLexicon();
	const token = romanizedWord.trim();
	if (!token || maxCandidates <= 0) return [];

	if (isBypassedToken(token)) {
		return [{ text: token, confidence: 1, isAutoCommit: false, isVerbatim: true }];
	}

	const lower = token.toLowerCase();
	const previous = options.previousNepaliWord?.trim()
		? normalizeDevanagari(options.previousNepaliWord.trim())
		: null;

	const scores = new Map<string, number>();
	const offer = (word: string, score: number) => {
		const prev = scores.get(word);
		if (prev === undefined || score > prev) {
			scores.set(word, score);
		}
	};

	let hasExplicitNepaliAlias = false;

	for (const match of lexicon.lookupRomanized(lower)) {
		let s = 4.0 * match.quality * match.quality + 1.2 * frequencyNorm(match.entry.frequency);
		if (match.explicitAlias) {
			s += 1.5;
			hasExplicitNepaliAlias = true;
		}
		if (match.autoExact) {
			s += 0.8;
		}
		offer(match.entry.word, s);
	}

	if (lexicon.size > 0) {
		for (const morph of decomposeMorphology(lower, lexicon)) {
			offer(morph.text, morph.score);
		}
	}

	const generated = generatePhoneticCandidates(lower, 8);
	if (generated.length > 0) {
		const best = generated[0].logScore;
		for (const g of generated) {
			const rel = Math.sqrt(Math.exp(g.logScore - best));
			const entry = lexicon.entry(g.text);
			offer(g.text, entry ? 2.8 * rel + 1.2 * frequencyNorm(entry.frequency) : 2.4 * rel);
		}
	}

	const key = looseKey(lower);
	if (key.length >= 3) {
		for (const entry of lexicon.romanPrefixCompletions(key, 6)) {
			offer(entry.word, 1.0 + 0.8 * frequencyNorm(entry.frequency));
		}
	}

	if (previous) {
		for (const word of [...scores.keys()]) {
			const bw = lexicon.bigramWeight(previous, word);
			if (bw > 0) {
				scores.set(word, (scores.get(word) ?? 0) + 1.2 + (0.6 * bw) / 100);
			}
		}
	}

	const ranked = [...scores.entries()].sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0]));

	const isEnglish = ENGLISH_CODE_SWITCH_WORDS.has(lower);
	const englishFirst = isEnglish && !hasExplicitNepaliAlias;
	const devanagariSlots = maxCandidates === 1 ? 1 : maxCandidates - 1;
	const top = ranked.slice(0, devanagariSlots);
	const topScore = top[0]?.[1] ?? 0;

	const ordered: Array<[string, number, boolean]> = [];
	if (englishFirst) {
		ordered.push([token, topScore + 1.0, true]);
		for (const [word, score] of top) ordered.push([word, score, false]);
	} else {
		for (const [word, score] of top) ordered.push([word, score, false]);
		if (isEnglish) {
			ordered.splice(Math.min(1, ordered.length), 0, [token, topScore - 0.5, true]);
		} else {
			ordered.push([token, VERBATIM_SCORE, true]);
		}
	}

	const finalList = ordered.slice(0, maxCandidates);
	const confidences = softmax(finalList.map((item) => item[1]));
	let autoCommitAssigned = englishFirst;

	return finalList.map(([text, , isVerbatim], idx) => {
		const isAutoCommit = !autoCommitAssigned && !isVerbatim && idx === 0;
		if (isAutoCommit) autoCommitAssigned = true;
		return {
			text,
			confidence: confidences[idx],
			isAutoCommit,
			isVerbatim
		};
	});
}

const SENTENCE_TOKEN_RE =
	/\s+|https?:\/\/[^\s"'<>]+?(?=[.,!?;:)\]"']*(?:\s|$))|www\.[^\s"'<>]+?(?=[.,!?;:)\]"']*(?:\s|$))|[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}|[@#][A-Za-z0-9_-]+(?:\.[A-Za-z0-9_-]+)*|v?\d+(?:\.\d+)+(?:-[A-Za-z0-9.-]+)?|\d+:\d+|[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+(?:\/[^\s"'<>]*?)?(?=[.,!?;:)\]"']*(?:\s|$))|[^\s.,!?;:()"'।]+|[.,!?;:()"'।]+/g;

/**
 * Transliterates a multi-word Romanized Nepali sentence, preserving whitespace, punctuation,
 * code-switched English words, URLs/emails/handles, and word-to-word bigram context.
 */
export function transliterateSentence(
	input: string,
	overrides: Record<number, string> = {}
): SentenceTransliterationResult {
	if (!input) {
		return { output: '', tokens: [] };
	}

	// Split preserving whitespace, punctuation, URLs, emails, domains, handles, and version numbers intact.
	const parts = input.match(SENTENCE_TOKEN_RE) ?? [];
	const tokens: SentenceTokenResult[] = [];
	let previousNepaliWord: string | null = null;

	for (let i = 0; i < parts.length; i += 1) {
		const raw = parts[i];
		if (/^\s+$/.test(raw) || /^[.,!?;:()"'।]+$/.test(raw)) {
			tokens.push({ raw, isWord: false, selected: raw, candidates: [] });
			if (/[.!?।]/.test(raw)) {
				previousNepaliWord = null;
			}
			continue;
		}

		const candidates = transliterateWord(raw, { previousNepaliWord, maxCandidates: 5 });
		const defaultChoice = candidates.find((c) => c.isAutoCommit) ?? candidates[0];
		const chosen = overrides[i] ?? defaultChoice?.text ?? raw;
		const matchedCandidate = candidates.find((c) => c.text === chosen);

		if (matchedCandidate && !matchedCandidate.isVerbatim) {
			previousNepaliWord = chosen;
		} else if (!matchedCandidate && /[\u0900-\u097F]/.test(chosen)) {
			previousNepaliWord = chosen;
		}

		tokens.push({
			raw,
			isWord: true,
			selected: chosen,
			candidates
		});
	}

	return {
		output: tokens.map((t) => t.selected).join(''),
		tokens
	};
}

export { isBypassedToken, normalizeDevanagari };
