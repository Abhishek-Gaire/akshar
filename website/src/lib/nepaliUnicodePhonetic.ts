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
 * Verified Direct Nepali Unicode Phonetic (`nepali_unicode_phonetic`) layout data,
 * pure NFC Devanagari composition helpers, and Akshar layout comparison metadata.
 *
 * Key design guarantees:
 * - Implements the verified MPP Nepali Unicode Romanized mobile 11-11-8 grid
 *   (30 Normal keys + 30 Shift keys = 60 character keys).
 * - Dependent vowel signs and combining marks show U+25CC (dotted circle) on the
 *   keycap label ONLY and emit strictly pure Unicode Devanagari code points.
 * - Never emits U+25CC into composed text.
 */

export const DOTTED_CIRCLE = '\u25CC';
export const DEVANAGARI_VIRAMA = '\u094D';
export const DEVANAGARI_DANDA = '\u0964';
export const LAYOUT_FEEDBACK_ISSUE_URL = 'https://github.com/Rajsitaula/akshar/issues/new/choose';

export type PhoneticLayer = 'normal' | 'shift';

export interface KeyFace {
	/** Keycap display string (combining marks include U+25CC prefix for visual legibility ONLY). */
	label: string;
	/** Exact Unicode Devanagari string inserted into text (never contains U+25CC). */
	value: string;
	/** Canonical uppercase Unicode scalar label, e.g. "U+093E". */
	codePoint: string;
	/** Short readable English name for accessibility and tooltips. */
	nameEn: string;
	/** Short Nepali label/description for tooltips. */
	nameNe: string;
	/** True for dependent vowel signs, virama/halanta, anusvara, candrabindu, and visarga. */
	isCombining: boolean;
}

export interface PhoneticKeySpec {
	/** Stable key identifier such as "r1c1" .. "r3c8". */
	id: string;
	row: 1 | 2 | 3;
	col: number;
	/** Subtle top-right digit hint on Row 1 keys 1..10 ("1".."0"). */
	digitHint?: string;
	normal: KeyFace;
	shift: KeyFace;
}

export interface FlatPhoneticFace {
	keyId: string;
	row: 1 | 2 | 3;
	col: number;
	layer: PhoneticLayer;
	face: KeyFace;
}

export interface PracticeStep {
	keyId: string;
	row: 1 | 2 | 3;
	col: number;
	layer: PhoneticLayer;
	label: string;
	value: string;
	codePoint: string;
	isCombining: boolean;
	nameEn: string;
	nameNe: string;
}

export interface PracticeWordSpec {
	id: string;
	word: string;
	meaningEn: string;
	meaningNe: string;
	tipEn: string;
	tipNe: string;
	steps: readonly PracticeStep[];
}

export interface CodePointEntry {
	index: number;
	char: string;
	displayLabel: string;
	hex: string;
	decimal: number;
	isCombining: boolean;
	isDottedCircle: boolean;
}

export interface LayoutComparisonItem {
	id: string;
	nameEn: string;
	nameNe: string;
	tagEn: string;
	tagNe: string;
	sampleKeys: string;
	inputMethodEn: string;
	inputMethodNe: string;
	bestForEn: string;
	bestForNe: string;
	outputUnicodeDevanagari: boolean;
	outputLabelEn: string;
	outputLabelNe: string;
	highlight?: boolean;
}

function formatCodePoint(char: string): string {
	const cp = char.codePointAt(0);
	if (cp === undefined) return 'U+0000';
	return `U+${cp.toString(16).toUpperCase().padStart(4, '0')}`;
}

function makeBaseFace(value: string, nameEn: string, nameNe: string): KeyFace {
	return {
		label: value,
		value,
		codePoint: formatCodePoint(value),
		nameEn,
		nameNe,
		isCombining: false
	};
}

function makeCombiningFace(value: string, nameEn: string, nameNe: string): KeyFace {
	return {
		label: `${DOTTED_CIRCLE}${value}`,
		value,
		codePoint: formatCodePoint(value),
		nameEn,
		nameNe,
		isCombining: true
	};
}

const ROW_1: readonly PhoneticKeySpec[] = [
	{
		id: 'r1c1',
		row: 1,
		col: 1,
		digitHint: '1',
		normal: makeBaseFace('\u091F', 'Tta (ट)', 'ट'),
		shift: makeBaseFace('\u0920', 'Ttha (ठ)', 'ठ')
	},
	{
		id: 'r1c2',
		row: 1,
		col: 2,
		digitHint: '2',
		normal: makeCombiningFace('\u094C', 'Au vowel sign (औ-कार)', 'औ-कार मात्रा'),
		shift: makeBaseFace('\u0914', 'Independent Au (औ)', 'औ स्वर')
	},
	{
		id: 'r1c3',
		row: 1,
		col: 3,
		digitHint: '3',
		normal: makeCombiningFace('\u0947', 'E vowel sign (ए-कार)', 'ए-कार मात्रा'),
		shift: makeCombiningFace('\u0948', 'Ai vowel sign (ऐ-कार)', 'ऐ-कार मात्रा')
	},
	{
		id: 'r1c4',
		row: 1,
		col: 4,
		digitHint: '4',
		normal: makeBaseFace('\u0930', 'Ra (र)', 'र'),
		shift: makeCombiningFace('\u0943', 'Vocalic R sign (ऋ-कार)', 'ऋ-कार मात्रा')
	},
	{
		id: 'r1c5',
		row: 1,
		col: 5,
		digitHint: '5',
		normal: makeBaseFace('\u0924', 'Ta (त)', 'त'),
		shift: makeBaseFace('\u0925', 'Tha (थ)', 'थ')
	},
	{
		id: 'r1c6',
		row: 1,
		col: 6,
		digitHint: '6',
		normal: makeBaseFace('\u092F', 'Ya (य)', 'य'),
		shift: makeBaseFace('\u091E', 'Nya (ञ)', 'ञ')
	},
	{
		id: 'r1c7',
		row: 1,
		col: 7,
		digitHint: '7',
		normal: makeCombiningFace('\u0941', 'Short U sign (ह्रस्व उ-कार)', 'ह्रस्व उ-कार मात्रा'),
		shift: makeCombiningFace('\u0942', 'Long Uu sign (दीर्घ ऊ-कार)', 'दीर्घ ऊ-कार मात्रा')
	},
	{
		id: 'r1c8',
		row: 1,
		col: 8,
		digitHint: '8',
		normal: makeCombiningFace('\u093F', 'Short I sign (ह्रस्व इ-कार)', 'ह्रस्व इ-कार मात्रा'),
		shift: makeCombiningFace('\u0940', 'Long Ii sign (दीर्घ ई-कार)', 'दीर्घ ई-कार मात्रा')
	},
	{
		id: 'r1c9',
		row: 1,
		col: 9,
		digitHint: '9',
		normal: makeCombiningFace('\u094B', 'O vowel sign (ओ-कार)', 'ओ-कार मात्रा'),
		shift: makeBaseFace('\u0913', 'Independent O (ओ)', 'ओ स्वर')
	},
	{
		id: 'r1c10',
		row: 1,
		col: 10,
		digitHint: '0',
		normal: makeBaseFace('\u092A', 'Pa (प)', 'प'),
		shift: makeBaseFace('\u092B', 'Pha (फ)', 'फ')
	},
	{
		id: 'r1c11',
		row: 1,
		col: 11,
		normal: makeBaseFace('\u0907', 'Independent I (इ)', 'इ स्वर'),
		shift: makeBaseFace('\u0908', 'Independent Ii (ई)', 'ई स्वर')
	}
];

const ROW_2: readonly PhoneticKeySpec[] = [
	{
		id: 'r2c1',
		row: 2,
		col: 1,
		normal: makeCombiningFace('\u093E', 'Aa vowel sign (आ-कार)', 'आ-कार मात्रा'),
		shift: makeBaseFace('\u0906', 'Independent Aa (आ)', 'आ स्वर')
	},
	{
		id: 'r2c2',
		row: 2,
		col: 2,
		normal: makeBaseFace('\u0938', 'Sa (स)', 'स'),
		shift: makeBaseFace('\u0936', 'Palatal Sha (श)', 'तालाव्य श')
	},
	{
		id: 'r2c3',
		row: 2,
		col: 3,
		normal: makeBaseFace('\u0926', 'Da (द)', 'द'),
		shift: makeBaseFace('\u0927', 'Dha (ध)', 'ध')
	},
	{
		id: 'r2c4',
		row: 2,
		col: 4,
		normal: makeBaseFace('\u0909', 'Independent U (उ)', 'उ स्वर'),
		shift: makeBaseFace('\u090A', 'Independent Uu (ऊ)', 'ऊ स्वर')
	},
	{
		id: 'r2c5',
		row: 2,
		col: 5,
		normal: makeBaseFace('\u0917', 'Ga (ग)', 'ग'),
		shift: makeBaseFace('\u0918', 'Gha (घ)', 'घ')
	},
	{
		id: 'r2c6',
		row: 2,
		col: 6,
		normal: makeBaseFace('\u0939', 'Ha (ह)', 'ह'),
		shift: makeBaseFace('\u0905', 'Independent A (अ)', 'अ स्वर')
	},
	{
		id: 'r2c7',
		row: 2,
		col: 7,
		normal: makeBaseFace('\u091C', 'Ja (ज)', 'ज'),
		shift: makeBaseFace('\u091D', 'Jha (झ)', 'झ')
	},
	{
		id: 'r2c8',
		row: 2,
		col: 8,
		normal: makeBaseFace('\u0915', 'Ka (क)', 'क'),
		shift: makeBaseFace('\u0916', 'Kha (ख)', 'ख')
	},
	{
		id: 'r2c9',
		row: 2,
		col: 9,
		normal: makeBaseFace('\u0932', 'La (ल)', 'ल'),
		shift: makeBaseFace('\u0965', 'Double Danda (॥)', 'दीर्घ विराम (॥)')
	},
	{
		id: 'r2c10',
		row: 2,
		col: 10,
		normal: makeBaseFace('\u090F', 'Independent E (ए)', 'ए स्वर'),
		shift: makeBaseFace('\u0910', 'Independent Ai (ऐ)', 'ऐ स्वर')
	},
	{
		id: 'r2c11',
		row: 2,
		col: 11,
		normal: makeBaseFace('\u0950', 'Om (ॐ)', 'ॐ'),
		shift: makeCombiningFace('\u0903', 'Visarga (विसर्ग)', 'विसर्ग')
	}
];

const ROW_3: readonly PhoneticKeySpec[] = [
	{
		id: 'r3c1',
		row: 3,
		col: 1,
		normal: makeBaseFace('\u0937', 'Retroflex Sha (ष)', 'मूर्धन्य ष'),
		shift: makeBaseFace('\u090B', 'Independent Ri (ऋ)', 'ऋ स्वर')
	},
	{
		id: 'r3c2',
		row: 3,
		col: 2,
		normal: makeBaseFace('\u0921', 'Dda (ड)', 'ड'),
		shift: makeBaseFace('\u0922', 'Ddha (ढ)', 'ढ')
	},
	{
		id: 'r3c3',
		row: 3,
		col: 3,
		normal: makeBaseFace('\u091A', 'Ca (च)', 'च'),
		shift: makeBaseFace('\u091B', 'Cha (छ)', 'छ')
	},
	{
		id: 'r3c4',
		row: 3,
		col: 4,
		normal: makeBaseFace('\u0935', 'Va / Wa (व)', 'व'),
		shift: makeCombiningFace('\u0901', 'Candrabindu (चन्द्रबिन्दु)', 'चन्द्रबिन्दु')
	},
	{
		id: 'r3c5',
		row: 3,
		col: 5,
		normal: makeBaseFace('\u092C', 'Ba (ब)', 'ब'),
		shift: makeBaseFace('\u092D', 'Bha (भ)', 'भ')
	},
	{
		id: 'r3c6',
		row: 3,
		col: 6,
		normal: makeBaseFace('\u0928', 'Na (न)', 'न'),
		shift: makeBaseFace('\u0923', 'Retroflex Na (ण)', 'मूर्धन्य ण')
	},
	{
		id: 'r3c7',
		row: 3,
		col: 7,
		normal: makeBaseFace('\u092E', 'Ma (म)', 'म'),
		shift: makeCombiningFace('\u0902', 'Anusvara / Shirbindu (अनुस्वार)', 'अनुस्वार / शिरबिन्दु')
	},
	{
		id: 'r3c8',
		row: 3,
		col: 8,
		normal: makeCombiningFace('\u094D', 'Halanta / Virama (हलन्त)', 'हलन्त (आधा अक्षर)'),
		shift: makeBaseFace('\u0919', 'Nga (ङ)', 'ङ')
	}
];

export const NEPALI_UNICODE_PHONETIC_ROWS: readonly [
	readonly PhoneticKeySpec[],
	readonly PhoneticKeySpec[],
	readonly PhoneticKeySpec[]
] = [ROW_1, ROW_2, ROW_3];

export const NEPALI_UNICODE_PHONETIC_KEYS: readonly PhoneticKeySpec[] = [
	...ROW_1,
	...ROW_2,
	...ROW_3
];

export const NEPALI_UNICODE_PHONETIC_FACES: readonly FlatPhoneticFace[] =
	NEPALI_UNICODE_PHONETIC_KEYS.flatMap((key) => [
		{ keyId: key.id, row: key.row, col: key.col, layer: 'normal' as const, face: key.normal },
		{ keyId: key.id, row: key.row, col: key.col, layer: 'shift' as const, face: key.shift }
	]);

const KEY_BY_ID = new Map<string, PhoneticKeySpec>(
	NEPALI_UNICODE_PHONETIC_KEYS.map((key) => [key.id, key])
);

const FACE_BY_VALUE = new Map<string, FlatPhoneticFace>(
	NEPALI_UNICODE_PHONETIC_FACES.map((entry) => [entry.face.value, entry])
);

/** Returns true if a single Unicode character is a Devanagari combining sign/mark. */
export function isDevanagariCombiningMark(char: string): boolean {
	const cp = char.codePointAt(0);
	if (cp === undefined) return false;
	return (
		(cp >= 0x0901 && cp <= 0x0903) ||
		cp === 0x093c ||
		(cp >= 0x093e && cp <= 0x094d) ||
		(cp >= 0x0951 && cp <= 0x0957) ||
		(cp >= 0x0962 && cp <= 0x0963)
	);
}

/** Strips U+25CC dotted circle characters so keycap placeholders never enter composed text. */
export function stripDottedCircle(text: string): string {
	return text.replaceAll(DOTTED_CIRCLE, '');
}

/**
 * Pure Devanagari NFC composition helper for Direct Nepali Unicode Phonetic keystrokes.
 * - Never emits U+25CC (dotted circle).
 * - Guards against accidental double virama (् + ् -> ्).
 * - Returns canonical NFC Unicode output.
 */
export function appendPhoneticValue(currentText: string, value: string): string {
	const cleanCurrent = stripDottedCircle(currentText);
	const cleanInsert = stripDottedCircle(value);
	if (!cleanInsert) return cleanCurrent.normalize('NFC');

	if (cleanInsert === DEVANAGARI_VIRAMA && cleanCurrent.endsWith(DEVANAGARI_VIRAMA)) {
		return cleanCurrent.normalize('NFC');
	}

	return `${cleanCurrent}${cleanInsert}`.normalize('NFC');
}

/**
 * Code-point-step backspace deletion (matches Akshar's Devanagari deletion behavior:
 * strips trailing matra or halanta cleanly without wiping the whole syllable).
 */
export function backspaceCodePoint(currentText: string): string {
	const cps = Array.from(currentText);
	if (cps.length === 0) return '';
	cps.pop();
	return cps.join('').normalize('NFC');
}

/** Looks up the key spec by ID (e.g. "r2c6"). */
export function getPhoneticKeyById(keyId: string): PhoneticKeySpec | undefined {
	return KEY_BY_ID.get(keyId);
}

/** Looks up the key and layer that emits the given pure Unicode Devanagari character. */
export function findPhoneticFaceForChar(char: string): FlatPhoneticFace | undefined {
	return FACE_BY_VALUE.get(char);
}

/** Composes an ordered list of keystroke steps through the pure composition helper. */
export function composePhoneticKeystrokes(
	steps: ReadonlyArray<{ keyId: string; layer: PhoneticLayer }>
): string {
	let output = '';
	for (const step of steps) {
		const key = KEY_BY_ID.get(step.keyId);
		if (!key) {
			throw new Error(`Unknown phonetic key id: ${step.keyId}`);
		}
		const face = step.layer === 'shift' ? key.shift : key.normal;
		output = appendPhoneticValue(output, face.value);
	}
	return output;
}

/**
 * Decomposes an NFC Nepali word into exact keystroke steps on the 60-key
 * `nepali_unicode_phonetic` grid. Throws if any character is not typable on the grid.
 */
export function decomposeWordToKeystrokes(word: string): PracticeStep[] {
	const normalized = word.normalize('NFC');
	const steps: PracticeStep[] = [];
	for (const ch of Array.from(normalized)) {
		const match = FACE_BY_VALUE.get(ch);
		if (!match) {
			throw new Error(
				`Character "${ch}" (${formatCodePoint(ch)}) in "${word}" is not mapped on nepali_unicode_phonetic`
			);
		}
		steps.push({
			keyId: match.keyId,
			row: match.row,
			col: match.col,
			layer: match.layer,
			label: match.face.label,
			value: match.face.value,
			codePoint: match.face.codePoint,
			isCombining: match.face.isCombining,
			nameEn: match.face.nameEn,
			nameNe: match.face.nameNe
		});
	}
	return steps;
}

/** Inspects every Unicode scalar value in the composed text for verification and learning. */
export function inspectUnicodeCodePoints(text: string): CodePointEntry[] {
	return Array.from(text).map((char, index) => {
		const cp = char.codePointAt(0) ?? 0;
		const combining = isDevanagariCombiningMark(char);
		const isDottedCircle = char === DOTTED_CIRCLE;
		return {
			index,
			char,
			displayLabel: combining ? `${DOTTED_CIRCLE}${char}` : char === ' ' ? 'SPACE' : char,
			hex: `U+${cp.toString(16).toUpperCase().padStart(4, '0')}`,
			decimal: cp,
			isCombining: combining,
			isDottedCircle
		};
	});
}

function buildPracticeWord(
	id: string,
	word: string,
	meaningEn: string,
	meaningNe: string,
	tipEn: string,
	tipNe: string
): PracticeWordSpec {
	return {
		id,
		word: word.normalize('NFC'),
		meaningEn,
		meaningNe,
		tipEn,
		tipNe,
		steps: decomposeWordToKeystrokes(word)
	};
}

export const PRACTICE_WORDS: readonly PracticeWordSpec[] = [
	buildPracticeWord(
		'hamro',
		'हाम्रो',
		'our / ours',
		'हाम्रो',
		'Join म + ◌् + र to form the conjunct म्र, then add ◌ो.',
		'म + ◌् + र जोडेर म्र बन्छ, त्यसपछि ◌ो मात्रा थप्नुहोस्।'
	),
	buildPracticeWord(
		'nepali',
		'नेपाली',
		'Nepali',
		'नेपाली',
		'Uses Normal vowel signs ◌े and ◌ा, plus Shift ◌ी for long ई-कार.',
		'सामान्य तहमा ◌े र ◌ा तथा दीर्घ ई-कारका लागि Shift तहमा ◌ी प्रयोग गर्नुहोस्।'
	),
	buildPracticeWord(
		'akshar',
		'अक्षर',
		'letter / Akshar',
		'अक्षर',
		'Start with Shift अ, then form क्ष using क + ◌् + ष.',
		'Shift तहबाट अ लेख्नुहोस्, अनि क + ◌् + ष जोडेर क्ष बनाउनुहोस्।'
	),
	buildPracticeWord(
		'kathmandu',
		'काठमाडौं',
		'Kathmandu',
		'काठमाडौं',
		'Combines Shift ठ, vowel sign ◌ौ, and Shift अनुस्वार ◌ं.',
		'Shift तहको ठ, ◌ौ मात्रा र Shift तहको अनुस्वार ◌ं को अभ्यास गर्नुहोस्।'
	),
	buildPracticeWord(
		'vidyalaya',
		'विद्यालय',
		'school',
		'विद्यालय',
		'Forms द्य conjunct cleanly via द + ◌् + य in logical Unicode order.',
		'द + ◌् + य जोडेर मानक युनिकोड क्रममा द्य संयुक्त अक्षर बन्छ।'
	),
	buildPracticeWord(
		'samvidhan',
		'संविधान',
		'constitution',
		'संविधान',
		'Practices Shift ◌ं (anusvara), Normal ◌ि (short i-kar), and Shift ध.',
		'Shift ◌ं (अनुस्वार), सामान्य ◌ि (ह्रस्व इ-कार) र Shift ध को अभ्यास गर्नुहोस्।'
	)
];

export const AKSHAR_LAYOUT_COMPARISON: readonly LayoutComparisonItem[] = [
	{
		id: 'nepali_bakaman',
		nameEn: 'Nepali - Bakaman',
		nameNe: 'नेपाली - बकमान',
		tagEn: 'MPP Traditional',
		tagNe: 'MPP परम्परागत',
		sampleKeys: 'ब क म ा न ज व प',
		inputMethodEn: 'Direct Traditional Devanagari keys (MPP / LTK standard)',
		inputMethodNe: 'प्रत्यक्ष परम्परागत देवनागरी कुञ्जी (MPP / LTK मानक)',
		bestForEn: 'Professional typists, journalists, offices, and Traditional Nepali users',
		bestForNe: 'व्यावसायिक टाइपिस्ट, पत्रकार, कार्यालय र परम्परागत नेपाली प्रयोगकर्ता',
		outputUnicodeDevanagari: true,
		outputLabelEn: 'Standard Unicode Devanagari (NFC)',
		outputLabelNe: 'मानक युनिकोड देवनागरी (NFC)'
	},
	{
		id: 'nepali_bakaman_preeti',
		nameEn: 'Nepali - Preeti / Bakaman',
		nameNe: 'नेपाली - प्रीति / बकमान',
		tagEn: 'Preeti Half-Shift',
		tagNe: 'प्रीति आधा-अक्षर',
		sampleKeys: 'ब क म ा न + आधा अक्षर Shift',
		inputMethodEn: 'Preeti-style half-consonant Shift layer + optional pre-base इ-कार (ि)',
		inputMethodNe: 'प्रीति शैलीका आधा अक्षर Shift तह + ऐच्छिक पूर्व-आधार इ-कार (ि)',
		bestForEn: 'Legacy Preeti typists transitioning smoothly to clean Unicode',
		bestForNe: 'प्रीति बानी भएका प्रयोगकर्ताका लागि शुद्ध युनिकोडमा सहज रूपान्तरण',
		outputUnicodeDevanagari: true,
		outputLabelEn: 'Standard Unicode Devanagari (NFC)',
		outputLabelNe: 'मानक युनिकोड देवनागरी (NFC)'
	},
	{
		id: 'nepali_romanized',
		nameEn: 'Nepali - Romanized',
		nameNe: 'नेपाली - रोमनाइज्ड',
		tagEn: 'Smart Transliteration',
		tagNe: 'स्मार्ट ट्रान्सलिटरेसन',
		sampleKeys: 'hamro -> हाम्रो',
		inputMethodEn: 'English QWERTY letters transliterated offline with Nepali context',
		inputMethodNe: 'अङ्ग्रेजी QWERTY अक्षरलाई अफलाइन नेपाली सन्दर्भसहित देवनागरीमा रूपान्तरण',
		bestForEn: 'Everyday chat, bilingual Nepali-English typing, and fastest zero-learning start',
		bestForNe: 'दैनिक च्याट, मिश्रित नेपाली-अङ्ग्रेजी र बिना सिकाइ छिटो टाइप गर्न',
		outputUnicodeDevanagari: true,
		outputLabelEn: 'Standard Unicode Devanagari (NFC)',
		outputLabelNe: 'मानक युनिकोड देवनागरी (NFC)'
	},
	{
		id: 'nepali_unicode_phonetic',
		nameEn: 'Nepali - Unicode Phonetic',
		nameNe: 'नेपाली - युनिकोड ध्वन्यात्मक',
		tagEn: 'Community Requested · Direct QWERTY',
		tagNe: 'सामुदायिक माग · प्रत्यक्ष QWERTY',
		sampleKeys: 'ट ◌ौ ◌े र त य',
		inputMethodEn: 'Direct Devanagari keycaps mapped phonetically to QWERTY (MPP mobile 11-11-8)',
		inputMethodNe: 'QWERTY ध्वनिअनुसार सिधै देवनागरी कुञ्जी (MPP मोबाइल ११-११-८ ग्रिड)',
		bestForEn: 'Users who want exact direct Unicode key-per-sound control without transliteration guessing',
		bestForNe: 'ट्रान्सलिटरेसन अनुमान बिना ध्वनिअनुसार सिधै शुद्ध युनिकोड टाइप गर्न चाहनेहरू',
		outputUnicodeDevanagari: true,
		outputLabelEn: 'Standard Unicode Devanagari (NFC)',
		outputLabelNe: 'मानक युनिकोड देवनागरी (NFC)',
		highlight: true
	},
	{
		id: 'nepali_alphabet',
		nameEn: 'Nepali - Alphabet',
		nameNe: 'नेपाली - वर्णमाला',
		tagEn: 'Direct Varnamala',
		tagNe: 'प्रत्यक्ष वर्णमाला',
		sampleKeys: 'अ आ इ ई उ · क ख ग घ',
		inputMethodEn: 'Ordered Devanagari vowels and consonants arranged in Varnamala order',
		inputMethodNe: 'नेपाली वर्णमालाको क्रममा सजिलै देखिने स्वर र व्यञ्जन कुञ्जी',
		bestForEn: 'Beginners, students, elders, and occasional typists who prefer alphabetical order',
		bestForNe: 'नयाँ प्रयोगकर्ता, विद्यार्थी र वर्णमाला क्रम मन पराउनेहरू',
		outputUnicodeDevanagari: true,
		outputLabelEn: 'Standard Unicode Devanagari (NFC)',
		outputLabelNe: 'मानक युनिकोड देवनागरी (NFC)'
	},
	{
		id: 'qwerty',
		nameEn: 'English - US',
		nameNe: 'अङ्ग्रेजी - US',
		tagEn: 'Standard QWERTY',
		tagNe: 'मानक QWERTY',
		sampleKeys: 'Q W E R T Y U I O P',
		inputMethodEn: 'Standard English QWERTY with one-tap globe switching alongside Nepali layouts',
		inputMethodNe: 'नेपाली लेआउटसँगै एकै ट्यापमा बदल्न मिल्ने मानक अङ्ग्रेजी QWERTY',
		bestForEn: 'English messages, emails, code, URLs, and international technical text',
		bestForNe: 'अङ्ग्रेजी सन्देश, इमेल, कोड, URL र प्राविधिक लेखाइ',
		outputUnicodeDevanagari: false,
		outputLabelEn: 'Standard Latin / ASCII Unicode',
		outputLabelNe: 'मानक ल्याटिन / अङ्ग्रेजी युनिकोड'
	}
];
