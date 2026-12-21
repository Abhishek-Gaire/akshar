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

import { describe, expect, it } from 'vitest';
import { encodeQrCode, gfMul, renderQrSvgPath, rsComputeEcc } from './qr';
import { FDROID_DISTRIBUTION, getFdroidQrPayload } from './releases';

function maskPredicate(mask: number, row: number, col: number): boolean {
	switch (mask) {
		case 0:
			return (row + col) % 2 === 0;
		case 1:
			return row % 2 === 0;
		case 2:
			return col % 3 === 0;
		case 3:
			return (row + col) % 3 === 0;
		case 4:
			return (Math.floor(row / 2) + Math.floor(col / 3)) % 2 === 0;
		case 5:
			return ((row * col) % 2) + ((row * col) % 3) === 0;
		case 6:
			return (((row * col) % 2) + ((row * col) % 3)) % 2 === 0;
		case 7:
			return (((row + col) % 2) + ((row * col) % 3)) % 2 === 0;
		default:
			return false;
	}
}

// Verify Reed-Solomon syndromes equal 0 for all roots alpha^0 .. alpha^(eccLen-1)
function verifyRsSyndromesZero(data: Uint8Array, ecc: Uint8Array): boolean {
	const full = new Uint8Array(data.length + ecc.length);
	full.set(data, 0);
	full.set(ecc, data.length);
	let root = 1;
	for (let k = 0; k < ecc.length; k++) {
		let acc = 0;
		for (let i = 0; i < full.length; i++) {
			acc = gfMul(acc, root) ^ full[i];
		}
		if (acc !== 0) return false;
		root = gfMul(root, 2);
	}
	return true;
}

describe('ISO/IEC 18004 QR Code Generator for F-Droid Repo URL', () => {
	it('produces valid Reed-Solomon error-correction codewords with zero syndromes', () => {
		const sample = new Uint8Array([0x40, 0xd2, 0x75, 0x47, 0x76, 0x17, 0x32, 0x06, 0x27, 0x26, 0x96, 0xc6, 0xc6, 0x96, 0x70, 0xec]);
		const ecc = rsComputeEcc(sample, 10);
		expect(ecc).toHaveLength(10);
		expect(verifyRsSyndromesZero(sample, ecc)).toBe(true);
	});

	it('encodes bare Akshar F-Droid repo URL into a valid scannable Version 4 QR matrix and SVG path', () => {
		const payload = getFdroidQrPayload({ ...FDROID_DISTRIBUTION, repoFingerprint: null });
		expect(payload).toBe('fdroidrepos://rajsitaula.github.io/akshar/fdroid/repo');

		const qr = encodeQrCode(payload);
		expect(qr.version).toBe(4);
		expect(qr.size).toBe(33);
		expect(qr.mask).toBeGreaterThanOrEqual(0);
		expect(qr.mask).toBeLessThanOrEqual(7);

		// Verify all three 7x7 finder pattern cores and borders
		const checkFinder = (r0: number, c0: number) => {
			for (let dr = 0; dr < 7; dr++) {
				for (let dc = 0; dc < 7; dc++) {
					const expected =
						dr === 0 || dr === 6 || dc === 0 || dc === 6 || (dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4);
					expect(qr.modules[r0 + dr][c0 + dc]).toBe(expected);
				}
			}
		};
		checkFinder(0, 0);
		checkFinder(0, qr.size - 7);
		checkFinder(qr.size - 7, 0);

		// Verify timing patterns & fixed dark module
		for (let i = 8; i < qr.size - 8; i++) {
			expect(qr.modules[6][i]).toBe(i % 2 === 0);
			expect(qr.modules[i][6]).toBe(i % 2 === 0);
		}
		expect(qr.modules[qr.version * 4 + 9][8]).toBe(true);

		// Verify format info consistency between primary and secondary copies
		for (let i = 0; i < 6; i++) {
			expect(qr.modules[8][i]).toBe(qr.modules[qr.size - 1 - i][8]);
		}

		// Decode byte-mode header directly from unmasked Version 4 data stream (first 2 bytes = mode 4 + len 53)
		const isFunc = (r: number, c: number) => {
			if ((r <= 8 && c <= 8) || (r <= 8 && c >= qr.size - 8) || (r >= qr.size - 8 && c <= 8)) return true;
			if (r === 6 || c === 6) return true;
			if (r >= 24 && r <= 28 && c >= 24 && c <= 28) return true;
			return false;
		};
		const bits: number[] = [];
		let upward = true;
		for (let rightCol = qr.size - 1; rightCol >= 1 && bits.length < 24; rightCol -= 2) {
			if (rightCol === 6) rightCol = 5;
			for (let step = 0; step < qr.size && bits.length < 24; step++) {
				const r = upward ? qr.size - 1 - step : step;
				for (let dx = 0; dx < 2 && bits.length < 24; dx++) {
					const c = rightCol - dx;
					if (!isFunc(r, c)) {
						const unmasked = qr.modules[r][c] !== maskPredicate(qr.mask, r, c);
						bits.push(unmasked ? 1 : 0);
					}
				}
			}
			upward = !upward;
		}
		const mode = (bits[0] << 3) | (bits[1] << 2) | (bits[2] << 1) | bits[3];
		expect(mode).toBe(0b0100);

		const svg = renderQrSvgPath(qr, 4);
		expect(svg.viewBox).toBe('0 0 41 41');
		expect(svg.pathData.length).toBeGreaterThan(200);
	});

	it('encodes live fingerprinted Akshar F-Droid repo URI (Version 8, 130+ bytes) cleanly', () => {
		const uri = getFdroidQrPayload(FDROID_DISTRIBUTION);
		expect(uri).toBe(
			'fdroidrepos://rajsitaula.github.io/akshar/fdroid/repo?fingerprint=51836A658638598F7F3574868C4541375DECD34B2FD8C7BFD5912E948AE31A3E'
		);
		const qr = encodeQrCode(uri);
		expect(qr.version).toBe(8);
		expect(qr.size).toBe(49);
		expect(qr.modules[qr.version * 4 + 9][8]).toBe(true);
		const svg = renderQrSvgPath(qr, 4);
		expect(svg.viewBox).toBe('0 0 57 57');
		expect(svg.pathData.length).toBeGreaterThan(400);
	});
});
