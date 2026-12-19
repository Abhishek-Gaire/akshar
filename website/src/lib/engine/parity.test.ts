import { describe, expect, it } from 'vitest';
import {
	isBypassedToken,
	transliterateSentence,
	transliterateWord
} from './transliterator';
import { NepaliLexicon } from './lexicon';

describe('Akshar Romanized Nepali Engine Parity', () => {
	it('matches core chat and standard transliteration variations', () => {
		const cases: Array<[string, string]> = [
			['chha', 'छ'],
			['cha', 'छ'],
			['xa', 'छ'],
			['chhaina', 'छैन'],
			['xaina', 'छैन'],
			['chaina', 'छैन'],
			['ramro', 'राम्रो'],
			['raamro', 'राम्रो'],
			['huncha', 'हुन्छ'],
			['hunchha', 'हुन्छ'],
			['hunxa', 'हुन्छ'],
			['janchu', 'जान्छु'],
			['janchhu', 'जान्छु'],
			['janxu', 'जान्छु'],
			['namaste', 'नमस्ते'],
			['nepal', 'नेपाल'],
			['kathmandu', 'काठमाडौँ'],
			['dhanyabad', 'धन्यवाद'],
			['dhanyawad', 'धन्यवाद'],
			['tapai', 'तपाईं'],
			['tapain', 'तपाईं'],
			['garchu', 'गर्छु'],
			['garxu', 'गर्छु']
		];

		for (const [roman, expected] of cases) {
			const candidates = transliterateWord(roman);
			expect(candidates.length, `candidates for ${roman}`).toBeGreaterThan(0);
			expect(candidates[0].text, `${roman} top candidate`).toBe(expected);
			expect(candidates[0].isAutoCommit, `${roman} auto-commit`).toBe(true);
			expect(candidates.some((c) => c.isVerbatim && c.text === roman)).toBe(true);
		}
	});

	it('offers both काठमाडौँ and काठमाडौं for kathmandu', () => {
		const candidates = transliterateWord('kathmandu');
		const texts = candidates.map((c) => c.text);
		expect(texts[0]).toBe('काठमाडौँ');
		expect(texts).toContain('काठमाडौं');
	});

	it('transliterates mixed Nepali–English sentence naturally', () => {
		const result = transliterateSentence('aaja office jaana ali dhila hunchha');
		expect(result.output).toBe('आज office जान अलि ढिला हुन्छ');
	});

	it('bypasses URLs, emails, handles, hashtags, numbers, and identifiers verbatim', () => {
		const bypassed = [
			'https://akshar.org/lab',
			'www.example.com',
			'user@example.com',
			'@akshar_np',
			'#nepal',
			'2081',
			'v0.1.0-alpha.1',
			'snake_case',
			'camelCase',
			'नमस्ते'
		];

		for (const token of bypassed) {
			expect(isBypassedToken(token), token).toBe(true);
			const res = transliterateWord(token);
			expect(res).toEqual([
				{ text: token, confidence: 1, isAutoCommit: false, isVerbatim: true }
			]);
		}
	});

	it('applies bigram context boost for likely Nepali continuations', () => {
		const withContext = transliterateWord('naam', { previousNepaliWord: 'मेरो' });
		const withoutContext = transliterateWord('naam');
		expect(withContext[0].text).toBe('नाम');
		expect(withContext[0].confidence).toBeGreaterThanOrEqual(withoutContext[0].confidence);

		const goHome = transliterateWord('janchhu', { previousNepaliWord: 'घर' });
		expect(goHome[0].text).toBe('जान्छु');
	});

	it('generates canonical Devanagari via phonetic lattice even without lexicon', () => {
		const emptyLexicon = new NepaliLexicon('', '');
		const kalam = transliterateWord('kalam', { lexicon: emptyLexicon });
		expect(kalam[0].text).toBe('कलम');

		const sundar = transliterateWord('sundar', { lexicon: emptyLexicon });
		expect(sundar[0].text).toBe('सुन्दर');

		const namaste = transliterateWord('namaste', { lexicon: emptyLexicon });
		expect(namaste[0].text).toBe('नमस्ते');
	});
});
