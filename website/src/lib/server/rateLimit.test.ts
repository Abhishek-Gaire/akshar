import { describe, expect, it } from 'vitest';
import { SlidingWindowRateLimiter } from './rateLimit';

describe('SlidingWindowRateLimiter', () => {
	it('enforces per-IP and per-bucket limits and resets after sliding window elapses', () => {
		let now = 1_000_000;
		const limiter = new SlidingWindowRateLimiter({ now: () => now });
		const rule = { maxRequests: 3, windowMs: 60_000 };

		expect(limiter.check('10.0.0.1', 'submit', rule).allowed).toBe(true);
		now += 10_000;
		expect(limiter.check('10.0.0.1', 'submit', rule).allowed).toBe(true);
		now += 10_000;
		const third = limiter.check('10.0.0.1', 'submit', rule);
		expect(third.allowed).toBe(true);
		expect(third.remaining).toBe(0);

		// 4th request within 60s window is blocked
		const blocked = limiter.check('10.0.0.1', 'submit', rule);
		expect(blocked.allowed).toBe(false);
		expect(blocked.retryAfterSeconds).toBe(40);

		// Independent bucket & independent IP remain unaffected
		expect(limiter.check('10.0.0.1', 'vote', rule).allowed).toBe(true);
		expect(limiter.check('10.0.0.2', 'submit', rule).allowed).toBe(true);

		// Advance past oldest timestamp expiry (41s later)
		now += 41_000;
		const recovered = limiter.check('10.0.0.1', 'submit', rule);
		expect(recovered.allowed).toBe(true);
	});
});
