import { getContext, setContext } from 'svelte';
import type { Locale, ThemeMode } from './i18n';

const PREFS_KEY = Symbol('akshar-preferences');

export class PreferencesState {
	locale = $state<Locale>('en');
	theme = $state<ThemeMode>('light');

	constructor(initialLocale: Locale, initialTheme: ThemeMode) {
		this.locale = initialLocale;
		this.theme = initialTheme;
	}

	setLocale(next: Locale): void {
		this.locale = next;
		if (typeof document !== 'undefined') {
			document.cookie = `akshar_lang=${next}; Path=/; Max-Age=31536000; SameSite=Lax`;
			document.documentElement.lang = next === 'ne' ? 'ne' : 'en';
		}
	}

	toggleLocale(): void {
		this.setLocale(this.locale === 'en' ? 'ne' : 'en');
	}

	setTheme(next: ThemeMode): void {
		this.theme = next;
		if (typeof document !== 'undefined') {
			document.cookie = `akshar_theme=${next}; Path=/; Max-Age=31536000; SameSite=Lax`;
			document.documentElement.dataset.theme = next;
		}
	}

	toggleTheme(): void {
		this.setTheme(this.theme === 'light' ? 'dark' : 'light');
	}
}

export function initPreferences(initialLocale: Locale, initialTheme: ThemeMode): PreferencesState {
	const state = new PreferencesState(initialLocale, initialTheme);
	setContext(PREFS_KEY, state);
	return state;
}

export function usePreferences(): PreferencesState {
	return getContext<PreferencesState>(PREFS_KEY);
}
