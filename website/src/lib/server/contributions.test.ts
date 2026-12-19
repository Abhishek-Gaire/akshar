import { describe, expect, it } from 'vitest';
import { ContributionService } from './contributions';
import { createInMemoryStore } from './db';

describe('Akshar Lab Contributions & Moderation State Machine', () => {
	it('creates pending submissions, blocks duplicates, and transitions pending -> verified at 3 votes', async () => {
		const store = createInMemoryStore({ seed: false });
		const service = new ContributionService(store);

		const created = await service.submitContribution({
			kind: 'transliteration',
			romanizedInput: 'ramro',
			devanagariText: 'राम्रो',
			alternativeSpellings: ['raamro'],
			contributorHandle: 'typist1',
			cc0Consent: true
		});
		expect(created.ok).toBe(true);
		if (!created.ok) return;
		expect(created.data.status).toBe('pending');

		// Duplicate detection
		const dup = await service.submitContribution({
			kind: 'transliteration',
			romanizedInput: 'RAMRO',
			devanagariText: 'राम्रो',
			cc0Consent: true
		});
		expect(dup.ok).toBe(false);
		if (!dup.ok) {
			expect(dup.status).toBe(409);
			expect(dup.code).toBe('duplicate_contribution');
		}

		// Duplicate vote from same voter rejected
		const v1 = await service.voteOnContribution(created.data.id, {
			voterFingerprint: 'voter-a',
			voteType: 'verify',
			comment: 'Standard Nepali spelling confirmed'
		});
		expect(v1.ok).toBe(true);
		if (v1.ok) {
			expect(v1.data.vote.comment).toBe('Standard Nepali spelling confirmed');
		}
		const dupVote = await service.voteOnContribution(created.data.id, {
			voterFingerprint: 'voter-a',
			voteType: 'verify'
		});
		expect(dupVote.ok).toBe(false);

		// Votes 2 and 3 auto-verify
		const v2 = await service.voteOnContribution(created.data.id, {
			voterFingerprint: 'voter-b',
			voteType: 'verify'
		});
		expect(v2.ok && v2.data.contribution.status).toBe('pending');

		const v3 = await service.voteOnContribution(created.data.id, {
			voterFingerprint: 'voter-c',
			voteType: 'verify'
		});
		expect(v3.ok).toBe(true);
		if (v3.ok) {
			expect(v3.data.contribution.status).toBe('verified');
			expect(v3.data.contribution.verifiedAt).toBeTruthy();
		}
	});

	it('transitions conflicting votes to disputed and rejects at 3 rejections', async () => {
		const service = new ContributionService(createInMemoryStore({ seed: false }));

		// Conflicting votes -> disputed
		const c1 = await service.submitContribution({
			kind: 'dictionary',
			devanagariText: 'भन्ज्याङ',
			romanizedInput: 'bhanjyang',
			cc0Consent: true
		});
		expect(c1.ok).toBe(true);
		if (!c1.ok) return;

		await service.voteOnContribution(c1.data.id, { voterFingerprint: 'v1', voteType: 'verify' });
		await service.voteOnContribution(c1.data.id, { voterFingerprint: 'v2', voteType: 'verify' });
		const conflict = await service.voteOnContribution(c1.data.id, {
			voterFingerprint: 'v3',
			voteType: 'reject'
		});
		expect(conflict.ok).toBe(true);
		if (conflict.ok) {
			expect(conflict.data.contribution.status).toBe('disputed');
		}

		// 3 rejections -> rejected
		const c2 = await service.submitContribution({
			kind: 'dictionary',
			devanagariText: 'अवैधशब्द',
			cc0Consent: true
		});
		expect(c2.ok).toBe(true);
		if (!c2.ok) return;

		await service.voteOnContribution(c2.data.id, { voterFingerprint: 'r1', voteType: 'reject' });
		await service.voteOnContribution(c2.data.id, { voterFingerprint: 'r2', voteType: 'reject' });
		const r3 = await service.voteOnContribution(c2.data.id, {
			voterFingerprint: 'r3',
			voteType: 'reject'
		});
		expect(r3.ok).toBe(true);
		if (r3.ok) {
			expect(r3.data.contribution.status).toBe('rejected');
		}
	});

	it('quarantines PII abuse reports immediately and exports ONLY verified records in JSONL', async () => {
		const service = new ContributionService(createInMemoryStore({ seed: false }));

		const verifiedItem = await service.submitContribution({
			kind: 'transliteration',
			romanizedInput: 'hunchha',
			devanagariText: 'हुन्छ',
			alternativeSpellings: ['huncha', 'hunxa'],
			contributorHandle: 'linguist_np',
			cc0Consent: true
		});
		const pendingItem = await service.submitContribution({
			kind: 'transliteration',
			romanizedInput: 'thiyo',
			devanagariText: 'थियो',
			cc0Consent: true
		});
		const rejectedItem = await service.submitContribution({
			kind: 'dictionary',
			devanagariText: 'गलत',
			cc0Consent: true
		});
		const piiFlaggedItem = await service.submitContribution({
			kind: 'sentence',
			romanizedInput: 'mero ghar pokhara ho',
			devanagariText: 'मेरो घर पोखरा हो',
			sentenceTag: 'standard',
			cc0Consent: true
		});

		expect(verifiedItem.ok && pendingItem.ok && rejectedItem.ok && piiFlaggedItem.ok).toBe(true);
		if (!verifiedItem.ok || !pendingItem.ok || !rejectedItem.ok || !piiFlaggedItem.ok) return;

		// Admin approves verifiedItem and rejects rejectedItem
		const modOk = await service.adminModerate(verifiedItem.data.id, {
			actor: 'maintainer',
			action: 'verify',
			reason: 'Confirmed standard Nepali'
		});
		expect(modOk.ok && modOk.data.status).toBe('verified');

		const modRej = await service.adminModerate(rejectedItem.data.id, {
			actor: 'maintainer',
			action: 'reject',
			reason: 'Not a valid target entry'
		});
		expect(modRej.ok && modRej.data.status).toBe('rejected');

		// Single PII report immediately quarantines piiFlaggedItem -> disputed
		const report = await service.reportContribution(piiFlaggedItem.data.id, {
			reporterFingerprint: 'rep-1',
			reason: 'pii',
			details: 'Flagged for review'
		});
		expect(report.ok && report.data.contribution.status).toBe('disputed');

		// Export MUST include ONLY verifiedItem (never pending, rejected, or disputed)
		const exported = await service.exportVerifiedJsonl();
		expect(exported.count).toBe(1);
		const lines = exported.jsonl.trim().split('\n');
		expect(lines).toHaveLength(1);
		const parsed = JSON.parse(lines[0]) as { id: string; license: string; devanagari_text: string };
		expect(parsed.id).toBe(verifiedItem.data.id);
		expect(parsed.license).toBe('CC0-1.0');
		expect(parsed.devanagari_text).toBe('हुन्छ');

		// Leaderboard reflects verified non-anonymous contributor
		const stats = await service.getStats();
		expect(stats.leaderboard).toHaveLength(1);
		expect(stats.leaderboard[0].handle).toBe('linguist_np');
		expect(stats.leaderboard[0].verifiedCount).toBe(1);
	});
});
