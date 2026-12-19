import { getServerConfig } from './config';

export interface TurnstileVerificationResult {
	ok: boolean;
	bypassed: boolean;
	errorCodes?: string[];
	message?: string;
}

const SITEVERIFY_URL = 'https://challenges.cloudflare.com/turnstile/v0/siteverify';
let warnedUnconfigured = false;

export async function verifyTurnstileToken(
	token: string | undefined | null,
	remoteIp?: string,
	fetchImpl: typeof fetch = fetch
): Promise<TurnstileVerificationResult> {
	const cfg = getServerConfig();

	if (!cfg.turnstileSecretKey) {
		if (cfg.nodeEnv === 'production' && !warnedUnconfigured) {
			warnedUnconfigured = true;
			console.warn(
				'[akshar-lab] TURNSTILE_SECRET_KEY is not configured; Turnstile verification is bypassed. Configure Cloudflare Turnstile before public production deployment.'
			);
		}
		return { ok: true, bypassed: true };
	}

	const trimmed = (token ?? '').trim();
	if (!trimmed) {
		return {
			ok: false,
			bypassed: false,
			errorCodes: ['missing-input-response'],
			message: 'Please complete the human verification challenge before submitting.'
		};
	}

	const body = new URLSearchParams();
	body.set('secret', cfg.turnstileSecretKey);
	body.set('response', trimmed);
	if (remoteIp) {
		body.set('remoteip', remoteIp);
	}

	try {
		const res = await fetchImpl(SITEVERIFY_URL, {
			method: 'POST',
			headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
			body: body.toString()
		});

		if (!res.ok) {
			return {
				ok: false,
				bypassed: false,
				errorCodes: [`http_${res.status}`],
				message: 'Anti-spam verification service returned an error. Please retry.'
			};
		}

		const payload = (await res.json()) as {
			success?: boolean;
			'error-codes'?: string[];
		};

		if (payload.success === true) {
			return { ok: true, bypassed: false };
		}

		return {
			ok: false,
			bypassed: false,
			errorCodes: payload['error-codes'] ?? ['verification-failed'],
			message: 'Human verification check failed or expired. Please retry.'
		};
	} catch {
		return {
			ok: false,
			bypassed: false,
			errorCodes: ['network-error'],
			message: 'Unable to reach human verification service. Please retry.'
		};
	}
}
