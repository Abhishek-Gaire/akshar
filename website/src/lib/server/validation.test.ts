import { describe, expect, it } from 'vitest';
import {
	computeContentHash,
	detectPii,
	normalizeDevanagariText,
	validateContributionInput
} from './validation';

describe('Akshar Lab Validation & PII Protection', () => {
	it('normalizes Devanagari to canonical NFC and collapses double virama', () => {
		const doubled = 'क\u094D\u094Dष';
		expect(normalizeDevanagariText(`  ${doubled}  `)).toBe('क्ष');
	});

	it('accepts valid transliteration, dictionary, and sentence submissions', () => {
		const tr = validateContributionInput({
			kind: 'transliteration',
			romanizedInput: 'chha',
			devanagariText: 'छ',
			alternativeSpellings: 'cha, xa, CHA',
			contextNote: 'Everyday copula',
			contributorHandle: 'nepali_dev',
			cc0Consent: true
		});
		expect(tr.ok).toBe(true);
		if (tr.ok) {
			expect(tr.data.alternativeSpellings).toEqual(['cha', 'xa']);
			expect(tr.data.isAnonymous).toBe(false);
		}

		const sent = validateContributionInput({
			kind: 'sentence',
			romanizedInput: 'aaja office jaana ali dhila hunchha',
			devanagariText: 'आज office जान अलि ढिला हुन्छ',
			sentenceTag: 'mixed-nepali-english',
			cc0Consent: true
		});
		expect(sent.ok).toBe(true);

		for (const domain of [
			'everyday',
			'colloquial',
			'formal',
			'mixed_nepali_english',
			'geography'
		] as const) {
			const res = validateContributionInput({
				kind: 'sentence',
				romanizedInput: `kathmanduko mausam ${domain} ramro xa`,
				devanagariText: 'काठमाडौँको मौसम राम्रो छ',
				alternativeSpellings: ['kathmandu ko mausam ramro chha'],
				sentenceTag: domain,
				cc0Consent: true
			});
			expect(res.ok, `sentence domain ${domain}`).toBe(true);
			if (res.ok) {
				expect(res.data.sentenceTag).toBe(domain);
				expect(res.data.alternativeSpellings).toEqual(['kathmandu ko mausam ramro chha']);
			}
		}

		const dictWithDomain = validateContributionInput({
			kind: 'dictionary',
			devanagariText: 'भन्ज्याङ',
			romanizedInput: 'bhanjyang',
			alternativeSpellings: ['भञ्ज्याङ', 'bhanjyaang'],
			meaningPos: 'noun - mountain pass',
			sentenceTag: 'geography',
			cc0Consent: true
		});
		expect(dictWithDomain.ok).toBe(true);
		if (dictWithDomain.ok) {
			expect(dictWithDomain.data.sentenceTag).toBe('geography');
			expect(dictWithDomain.data.alternativeSpellings).toEqual(['भञ्ज्याङ', 'bhanjyaang']);
		}
	});

	it('requires explicit CC0 consent and Devanagari script', () => {
		const noConsent = validateContributionInput({
			kind: 'transliteration',
			romanizedInput: 'namaste',
			devanagariText: 'नमस्ते',
			cc0Consent: false
		});
		expect(noConsent.ok).toBe(false);

		const noDeva = validateContributionInput({
			kind: 'transliteration',
			romanizedInput: 'namaste',
			devanagariText: 'namaste',
			cc0Consent: true
		});
		expect(noDeva.ok).toBe(false);
	});

	it('blocks PII across emails, phone numbers, 13-19 digit cards, and credentials/tokens', () => {
		expect(detectPii('contact me at ram.sharma@example.com').hasPii).toBe(true);
		expect(detectPii('call +977 9841234567 today').hasPii).toBe(true);
		expect(detectPii('my number is 9801234567').hasPii).toBe(true);
		expect(detectPii('card 4532 1488 0343 6467').hasPii).toBe(true);
		expect(detectPii('password=supersecret123').hasPii).toBe(true);
		expect(detectPii('token ghp_1234567890abcdefghij123456').hasPii).toBe(true);

		const blocked = validateContributionInput({
			kind: 'sentence',
			romanizedInput: 'malai call gara 9841234567 ma',
			devanagariText: 'मलाई कल गर 9841234567 मा',
			sentenceTag: 'colloquial',
			cc0Consent: true
		});
		expect(blocked.ok).toBe(false);
		if (!blocked.ok) {
			expect(blocked.code).toBe('pii_detected');
		}
	});

	it('rejects obvious spam repetition and produces deterministic duplicate hashes', () => {
		const spam = validateContributionInput({
			kind: 'transliteration',
			romanizedInput: 'aaaaaaaaaaaa',
			devanagariText: 'आ',
			cc0Consent: true
		});
		expect(spam.ok).toBe(false);

		const h1 = computeContentHash({
			kind: 'transliteration',
			romanizedInput: 'Namaste ',
			devanagariText: 'नमस्ते',
			sentenceTag: null
		});
		const h2 = computeContentHash({
			kind: 'transliteration',
			romanizedInput: 'namaste',
			devanagariText: ' नमस्ते ',
			sentenceTag: null
		});
		expect(h1).toBe(h2);
	});
});
