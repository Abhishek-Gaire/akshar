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
 * Pure TypeScript ISO/IEC 18004 QR Code encoder (Versions 1-10, Byte mode, ECC Level M).
 * Zero external runtime dependencies; emits deterministic, camera-scannable SVG markup.
 */

export interface QrMatrix {
	version: number;
	size: number;
	mask: number;
	modules: boolean[][];
}

interface VersionSpecM {
	version: number;
	totalDataCodewords: number;
	eccPerBlock: number;
	groups: ReadonlyArray<readonly [blocks: number, dataCodewords: number]>;
	alignmentCenters: readonly number[];
}

// ISO/IEC 18004 Table 9 (Error Correction Level M) & Annex E (Alignment Patterns) for Versions 1..10
const VERSION_SPECS_M: readonly VersionSpecM[] = [
	{ version: 1, totalDataCodewords: 16, eccPerBlock: 10, groups: [[1, 16]], alignmentCenters: [] },
	{ version: 2, totalDataCodewords: 28, eccPerBlock: 16, groups: [[1, 28]], alignmentCenters: [6, 18] },
	{ version: 3, totalDataCodewords: 44, eccPerBlock: 26, groups: [[1, 44]], alignmentCenters: [6, 22] },
	{ version: 4, totalDataCodewords: 64, eccPerBlock: 18, groups: [[2, 32]], alignmentCenters: [6, 26] },
	{ version: 5, totalDataCodewords: 86, eccPerBlock: 24, groups: [[2, 43]], alignmentCenters: [6, 30] },
	{ version: 6, totalDataCodewords: 108, eccPerBlock: 16, groups: [[4, 27]], alignmentCenters: [6, 34] },
	{ version: 7, totalDataCodewords: 124, eccPerBlock: 18, groups: [[4, 31]], alignmentCenters: [6, 22, 38] },
	{ version: 8, totalDataCodewords: 154, eccPerBlock: 22, groups: [[2, 38], [2, 39]], alignmentCenters: [6, 24, 42] },
	{ version: 9, totalDataCodewords: 182, eccPerBlock: 22, groups: [[3, 36], [2, 37]], alignmentCenters: [6, 26, 46] },
	{ version: 10, totalDataCodewords: 216, eccPerBlock: 26, groups: [[4, 43], [1, 44]], alignmentCenters: [6, 28, 50] }
];

// GF(256) with primitive polynomial x^8 + x^4 + x^3 + x^2 + 1 (0x11d)
const GF_EXP = new Uint8Array(512);
const GF_LOG = new Uint8Array(256);
{
	let x = 1;
	for (let i = 0; i < 255; i++) {
		GF_EXP[i] = x;
		GF_LOG[x] = i;
		x <<= 1;
		if (x & 0x100) x ^= 0x11d;
	}
	for (let i = 255; i < 512; i++) {
		GF_EXP[i] = GF_EXP[i - 255];
	}
}

export function gfMul(a: number, b: number): number {
	if (a === 0 || b === 0) return 0;
	return GF_EXP[GF_LOG[a] + GF_LOG[b]];
}

export function rsGeneratorPoly(degree: number): Uint8Array {
	let poly = new Uint8Array([1]);
	for (let i = 0; i < degree; i++) {
		const next = new Uint8Array(poly.length + 1);
		const root = GF_EXP[i];
		for (let j = 0; j < poly.length; j++) {
			next[j] ^= poly[j];
			next[j + 1] ^= gfMul(poly[j], root);
		}
		poly = next;
	}
	return poly;
}

export function rsComputeEcc(data: Uint8Array, eccLen: number): Uint8Array {
	const gen = rsGeneratorPoly(eccLen);
	const rem = new Uint8Array(eccLen);
	for (let i = 0; i < data.length; i++) {
		const factor = data[i] ^ rem[0];
		for (let j = 0; j < eccLen - 1; j++) {
			rem[j] = rem[j + 1] ^ gfMul(gen[j + 1], factor);
		}
		rem[eccLen - 1] = gfMul(gen[eccLen], factor);
	}
	return rem;
}

function selectVersionM(byteLen: number): VersionSpecM {
	for (const spec of VERSION_SPECS_M) {
		const charCountBits = spec.version <= 9 ? 8 : 16;
		const capacityBytes = Math.floor((spec.totalDataCodewords * 8 - 4 - charCountBits) / 8);
		if (byteLen <= capacityBytes) {
			return spec;
		}
	}
	throw new Error(`QR payload (${byteLen} bytes) exceeds Version 10 ECC-M capacity`);
}

function encodeDataCodewords(bytes: Uint8Array, spec: VersionSpecM): Uint8Array {
	const bits: number[] = [];
	const pushBits = (val: number, len: number) => {
		for (let i = len - 1; i >= 0; i--) {
			bits.push((val >>> i) & 1);
		}
	};

	// Byte mode indicator (0100)
	pushBits(0b0100, 4);
	// Character count indicator (8 bits for V1-V9, 16 bits for V10)
	pushBits(bytes.length, spec.version <= 9 ? 8 : 16);
	for (let i = 0; i < bytes.length; i++) {
		pushBits(bytes[i], 8);
	}

	const maxBits = spec.totalDataCodewords * 8;
	const termLen = Math.min(4, maxBits - bits.length);
	pushBits(0, termLen);
	while (bits.length % 8 !== 0) {
		bits.push(0);
	}

	const codewords = new Uint8Array(spec.totalDataCodewords);
	let cwIdx = 0;
	for (let i = 0; i < bits.length; i += 8) {
		let b = 0;
		for (let j = 0; j < 8; j++) {
			b = (b << 1) | bits[i + j];
		}
		codewords[cwIdx++] = b;
	}
	let padToggle = 0;
	while (cwIdx < spec.totalDataCodewords) {
		codewords[cwIdx++] = padToggle === 0 ? 0xec : 0x11;
		padToggle ^= 1;
	}
	return codewords;
}

function interleaveBlocks(dataCodewords: Uint8Array, spec: VersionSpecM): Uint8Array {
	const dataBlocks: Uint8Array[] = [];
	const eccBlocks: Uint8Array[] = [];
	let offset = 0;
	let maxDataLen = 0;

	for (const [blockCount, cwCount] of spec.groups) {
		maxDataLen = Math.max(maxDataLen, cwCount);
		for (let b = 0; b < blockCount; b++) {
			const block = dataCodewords.slice(offset, offset + cwCount);
			offset += cwCount;
			dataBlocks.push(block);
			eccBlocks.push(rsComputeEcc(block, spec.eccPerBlock));
		}
	}

	const totalLen = dataCodewords.length + eccBlocks.length * spec.eccPerBlock;
	const out = new Uint8Array(totalLen);
	let pos = 0;

	for (let i = 0; i < maxDataLen; i++) {
		for (const block of dataBlocks) {
			if (i < block.length) {
				out[pos++] = block[i];
			}
		}
	}
	for (let i = 0; i < spec.eccPerBlock; i++) {
		for (const ecc of eccBlocks) {
			out[pos++] = ecc[i];
		}
	}
	return out;
}

// Compute 15-bit BCH(15,5) format info for ECC level M (bits 00) and mask 0..7
function computeFormatBitsM(mask: number): number {
	const data = (0b00 << 3) | (mask & 0b111); // ECC M = 00
	let rem = data << 10;
	const poly = 0b10100110111;
	for (let i = 14; i >= 10; i--) {
		if ((rem >>> i) & 1) {
			rem ^= poly << (i - 10);
		}
	}
	return ((data << 10) | rem) ^ 0b101010000010010;
}

// Compute 18-bit Golay(18,6) version info for versions 7..10
function computeVersionBits(version: number): number {
	let rem = version << 12;
	const poly = 0b1111100100101;
	for (let i = 17; i >= 12; i--) {
		if ((rem >>> i) & 1) {
			rem ^= poly << (i - 12);
		}
	}
	return (version << 12) | rem;
}

function maskBit(mask: number, row: number, col: number): boolean {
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

function buildFunctionGrid(spec: VersionSpecM): { modules: boolean[][]; isFunction: boolean[][] } {
	const size = spec.version * 4 + 17;
	const modules = Array.from({ length: size }, () => Array<boolean>(size).fill(false));
	const isFunction = Array.from({ length: size }, () => Array<boolean>(size).fill(false));

	const setFunc = (r: number, c: number, dark: boolean) => {
		if (r >= 0 && r < size && c >= 0 && c < size) {
			modules[r][c] = dark;
			isFunction[r][c] = true;
		}
	};

	// Finder patterns + 1-module white separator
	const drawFinder = (topR: number, leftC: number) => {
		for (let dr = -1; dr <= 7; dr++) {
			for (let dc = -1; dc <= 7; dc++) {
				const r = topR + dr;
				const c = leftC + dc;
				if (r < 0 || r >= size || c < 0 || c >= size) continue;
				const inOuter = dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6;
				const onBorder = dr === 0 || dr === 6 || dc === 0 || dc === 6;
				const inCore = dr >= 2 && dr <= 4 && dc >= 2 && dc <= 4;
				setFunc(r, c, inOuter && (onBorder || inCore));
			}
		}
	};
	drawFinder(0, 0);
	drawFinder(0, size - 7);
	drawFinder(size - 7, 0);

	// Timing patterns
	for (let i = 8; i < size - 8; i++) {
		setFunc(6, i, i % 2 === 0);
		setFunc(i, 6, i % 2 === 0);
	}

	// Alignment patterns
	const centers = spec.alignmentCenters;
	for (const cr of centers) {
		for (const cc of centers) {
			// Skip if overlapping any finder pattern
			if (
				(cr <= 8 && cc <= 8) ||
				(cr <= 8 && cc >= size - 9) ||
				(cr >= size - 9 && cc <= 8)
			) {
				continue;
			}
			for (let dr = -2; dr <= 2; dr++) {
				for (let dc = -2; dc <= 2; dc++) {
					const dist = Math.max(Math.abs(dr), Math.abs(dc));
					setFunc(cr + dr, cc + dc, dist !== 1);
				}
			}
		}
	}

	// Reserve format info strips + dark module
	for (let i = 0; i <= 8; i++) {
		if (i !== 6) {
			setFunc(8, i, false);
			setFunc(i, 8, false);
		}
	}
	for (let i = 0; i < 8; i++) {
		setFunc(8, size - 1 - i, false);
	}
	for (let i = 0; i < 7; i++) {
		setFunc(size - 1 - i, 8, false);
	}
	// Fixed dark module at (4*version + 9, 8)
	setFunc(spec.version * 4 + 9, 8, true);

	// Version info blocks for Version 7+
	if (spec.version >= 7) {
		const vBits = computeVersionBits(spec.version);
		for (let i = 0; i < 18; i++) {
			const bit = ((vBits >>> i) & 1) === 1;
			const a = Math.floor(i / 3);
			const b = size - 11 + (i % 3);
			setFunc(a, b, bit);
			setFunc(b, a, bit);
		}
	}

	return { modules, isFunction };
}

function drawFormatBits(modules: boolean[][], size: number, mask: number): void {
	const bits = computeFormatBitsM(mask);
	// Top-left horizontal & vertical
	for (let i = 0; i <= 5; i++) modules[8][i] = ((bits >>> (14 - i)) & 1) === 1;
	modules[8][7] = ((bits >>> 8) & 1) === 1;
	modules[8][8] = ((bits >>> 7) & 1) === 1;
	modules[7][8] = ((bits >>> 6) & 1) === 1;
	for (let i = 0; i <= 5; i++) modules[5 - i][8] = ((bits >>> (5 - i)) & 1) === 1;

	// Bottom-left vertical (bits 14..8) & top-right horizontal (bits 7..0)
	for (let i = 0; i < 7; i++) modules[size - 1 - i][8] = ((bits >>> (14 - i)) & 1) === 1;
	for (let i = 0; i < 8; i++) modules[8][size - 8 + i] = ((bits >>> (7 - i)) & 1) === 1;
}

function evaluatePenalty(modules: boolean[][]): number {
	const n = modules.length;
	let penalty = 0;

	// N1: 5+ consecutive same-color modules in row/col
	const runPenalty = (line: boolean[]) => {
		let p = 0;
		let run = 1;
		for (let i = 1; i < line.length; i++) {
			if (line[i] === line[i - 1]) {
				run++;
			} else {
				if (run >= 5) p += 3 + (run - 5);
				run = 1;
			}
		}
		if (run >= 5) p += 3 + (run - 5);
		return p;
	};
	for (let r = 0; r < n; r++) penalty += runPenalty(modules[r]);
	for (let c = 0; c < n; c++) {
		const col: boolean[] = [];
		for (let r = 0; r < n; r++) col.push(modules[r][c]);
		penalty += runPenalty(col);
	}

	// N2: 2x2 same-color blocks
	for (let r = 0; r < n - 1; r++) {
		for (let c = 0; c < n - 1; c++) {
			const v = modules[r][c];
			if (v === modules[r][c + 1] && v === modules[r + 1][c] && v === modules[r + 1][c + 1]) {
				penalty += 3;
			}
		}
	}

	// N3: finder-like 1:1:3:1:1 with 4 white modules on either side
	const patA = [true, false, true, true, true, false, true, false, false, false, false];
	const patB = [false, false, false, false, true, false, true, true, true, false, true];
	const matchPat = (line: boolean[], start: number, pat: boolean[]) => {
		for (let i = 0; i < 11; i++) if (line[start + i] !== pat[i]) return false;
		return true;
	};
	for (let r = 0; r < n; r++) {
		for (let c = 0; c <= n - 11; c++) {
			if (matchPat(modules[r], c, patA) || matchPat(modules[r], c, patB)) penalty += 40;
		}
	}
	for (let c = 0; c < n; c++) {
		const col = Array.from({ length: n }, (_, r) => modules[r][c]);
		for (let r = 0; r <= n - 11; r++) {
			if (matchPat(col, r, patA) || matchPat(col, r, patB)) penalty += 40;
		}
	}

	// N4: balance of dark modules
	let dark = 0;
	for (let r = 0; r < n; r++) for (let c = 0; c < n; c++) if (modules[r][c]) dark++;
	const pct = (dark * 100) / (n * n);
	const k = Math.floor(Math.abs(pct - 50) / 5);
	penalty += k * 10;
	return penalty;
}

export function encodeQrCode(text: string): QrMatrix {
	const bytes = new TextEncoder().encode(text);
	const spec = selectVersionM(bytes.length);
	const dataCw = encodeDataCodewords(bytes, spec);
	const stream = interleaveBlocks(dataCw, spec);
	const { modules: baseModules, isFunction } = buildFunctionGrid(spec);
	const size = baseModules.length;

	// Place interleaved bits in upward/downward 2-column zigzag skipping vertical timing column 6
	let bitIdx = 0;
	const totalBits = stream.length * 8;
	let upward = true;
	for (let rightCol = size - 1; rightCol >= 1; rightCol -= 2) {
		if (rightCol === 6) rightCol = 5;
		for (let step = 0; step < size; step++) {
			const r = upward ? size - 1 - step : step;
			for (let dx = 0; dx < 2; dx++) {
				const c = rightCol - dx;
				if (!isFunction[r][c]) {
					const bit =
						bitIdx < totalBits
							? ((stream[bitIdx >>> 3] >>> (7 - (bitIdx & 7))) & 1) === 1
							: false;
					baseModules[r][c] = bit;
					bitIdx++;
				}
			}
		}
		upward = !upward;
	}

	let bestMask = 0;
	let bestPenalty = Number.POSITIVE_INFINITY;
	let bestModules = baseModules;

	for (let mask = 0; mask < 8; mask++) {
		const cand = baseModules.map((row, r) =>
			row.map((val, c) => (isFunction[r][c] ? val : val !== maskBit(mask, r, c)))
		);
		drawFormatBits(cand, size, mask);
		const p = evaluatePenalty(cand);
		if (p < bestPenalty) {
			bestPenalty = p;
			bestMask = mask;
			bestModules = cand;
		}
	}

	return { version: spec.version, size, mask: bestMask, modules: bestModules };
}

export function renderQrSvgPath(matrix: QrMatrix, quietZone = 4): { viewBox: string; pathData: string } {
	const total = matrix.size + quietZone * 2;
	const parts: string[] = [];
	for (let r = 0; r < matrix.size; r++) {
		for (let c = 0; c < matrix.size; c++) {
			if (matrix.modules[r][c]) {
				parts.push(`M${c + quietZone},${r + quietZone}h1v1h-1z`);
			}
		}
	}
	return {
		viewBox: `0 0 ${total} ${total}`,
		pathData: parts.join('')
	};
}
