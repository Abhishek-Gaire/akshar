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
 * Inserts a Devanagari character or conjunct at the current caret selection of an input/textarea
 * and returns the updated string value.
 */
export function insertTextAtCursor(
	element: HTMLInputElement | HTMLTextAreaElement | null | undefined,
	currentValue: string,
	insertion: string
): { value: string; nextCaret: number } {
	const start = element?.selectionStart ?? currentValue.length;
	const end = element?.selectionEnd ?? start;
	const value = currentValue.slice(0, start) + insertion + currentValue.slice(end);
	const nextCaret = start + insertion.length;
	return { value, nextCaret };
}

/**
 * Merges already-added chip items with any uncommitted text left in the chip input box
 * when the contributor clicks Submit.
 */
export function mergeAlternativeSpellings(
	items: string[],
	draft: string,
	maxItems = 12,
	maxLength = 80
): string[] {
	const seen = new Set<string>();
	const result: string[] = [];

	const add = (raw: string) => {
		const cleaned = raw.normalize('NFC').replace(/\s+/g, ' ').trim();
		if (!cleaned || result.length >= maxItems) return;
		const clipped = cleaned.length > maxLength ? cleaned.slice(0, maxLength) : cleaned;
		const key = clipped.toLowerCase();
		if (seen.has(key)) return;
		seen.add(key);
		result.push(clipped);
	};

	for (const item of items) add(item);
	if (draft.trim()) {
		for (const part of draft.split(/[,\n;|]+/)) {
			add(part);
		}
	}

	return result;
}
