export interface ReleaseArtifact {
	id: 'offline' | 'full';
	nameEn: string;
	nameNe: string;
	badgeEn: string;
	badgeNe: string;
	filename: string;
	sha256: string | null;
	internetPermission: boolean;
	highlightsEn: string[];
	highlightsNe: string[];
}

export const CURRENT_RELEASE_TAG = 'v0.5.0-alpha.1';

export const RELEASE_ARTIFACTS: ReleaseArtifact[] = [
	{
		id: 'offline',
		nameEn: 'Strict Offline Edition (Debug Alpha)',
		nameNe: 'पूर्ण अफलाइन संस्करण (डिबग अल्फा)',
		badgeEn: 'Zero INTERNET permission',
		badgeNe: 'शून्य इन्टरनेट अनुमति',
		filename: 'akshar-v0.5.0-alpha.1-offline-debug.apk',
		sha256: '586cc169578967f619400ce8b0835356719ed7e528300e64b35b96e7b55edb8f',
		internetPermission: false,
		highlightsEn: [
			'CI-verified zero android.permission.INTERNET and zero RECORD_AUDIO (aapt2 + merged manifest + CycloneDX 1.5 SBOM)',
			'136,940-word compiled AKD1 Nepali binary lexicon with Leipzig CC-BY-4.0 frequencies/bigrams (0.50 ms p50, 0.00% FAR)',
			'Dedicated ZWJ / ZWNJ button left of Enter on all 4 direct Devanagari layouts + Long-Press Enter as Shift+Enter soft line break',
			'Onboarding layout picker, Smartbar Flag Language Switch, wider Spacebar, offline CLDR Nepali emoji search & in-app NOTICE/licenses'
		],
		highlightsNe: [
			'मर्ज गरिएको म्यानिफेस्ट र APK मा INTERNET र RECORD_AUDIO अनुमति पूर्णतः अनुपस्थित (CI र CycloneDX SBOM प्रमाणित)',
			'१,३६,९४० शब्दको कम्प्याक्ट AKD1 नेपाली शब्दकोश र Leipzig फ्रिक्वेन्सी/बाइग्राम (०.००% गलत अटोकरेक्ट)',
			'चारै प्रत्यक्ष देवनागरी लेआउटमा Enter को बायाँ ZWJ/ZWNJ बटन + Enter लामो थिच्दा Shift+Enter सफ्ट लाइन ब्रेक',
			'अनबोर्डिङ लेआउट छनोट, Smartbar झण्डा स्विच, फराकिलो स्पेसबार र अफलाइन CLDR नेपाली इमोजी खोज'
		]
	},
	{
		id: 'full',
		nameEn: 'Full Edition (Debug Alpha)',
		nameNe: 'पूर्ण संस्करण (डिबग अल्फा)',
		badgeEn: 'Optional Voice Typing (RECORD_AUDIO)',
		badgeNe: 'ऐच्छिक भ्वाइस टाइपिङ (RECORD_AUDIO)',
		filename: 'akshar-v0.5.0-alpha.1-full-debug.apk',
		sha256: 'e2a8daccf301da0b6aa533b19ae2262b6819bff9bc098ea0d6d41382fd566ed2',
		internetPermission: true,
		highlightsEn: [
			'Includes everything in Strict Offline Edition plus optional in-IME Voice Typing (RECORD_AUDIO, blocked in password fields)',
			'136,940-word offline Nepali lexicon, ZWJ/ZWNJ joiner key, Shift+Enter soft line break & reproducible CycloneDX 1.5 SBOMs',
			'Optional on-device handwriting, stylish text & offline phrase translation isolated from core typing',
			'Zero ads, zero trackers, zero background telemetry, zero keystroke uploads'
		],
		highlightsNe: [
			'पूर्ण अफलाइन संस्करणका सबै सुविधाका साथ ऐच्छिक भ्वाइस टाइपिङ (RECORD_AUDIO, पासवर्ड फिल्डमा बन्द)',
			'१,३६,९४० शब्दको अफलाइन नेपाली शब्दकोश, ZWJ/ZWNJ बटन, Shift+Enter र CycloneDX 1.5 SBOM',
			'ऐच्छिक हस्तलेखन र अनुवाद मोड्युलहरू मूल टाइपिङबाट अलग',
			'शून्य विज्ञापन, शून्य ट्र्याकर, शून्य पृष्ठभूमि टेलिमेट्री'
		]
	}
];

export const DOWNLOAD_EDITIONS = RELEASE_ARTIFACTS;

export function getReleaseArtifact(id: ReleaseArtifact['id']): ReleaseArtifact {
	return RELEASE_ARTIFACTS.find((artifact) => artifact.id === id) ?? RELEASE_ARTIFACTS[0];
}

export function buildSha256VerifyCommands(
	artifacts: readonly ReleaseArtifact[] = RELEASE_ARTIFACTS
): string {
	return artifacts
		.map((artifact) =>
			artifact.sha256
				? `sha256sum ${artifact.filename}\n# Expected: ${artifact.sha256}`
				: `curl -fsSLO https://github.com/Rajsitaula/akshar/releases/download/${CURRENT_RELEASE_TAG}/SHA256SUMS.txt\nsha256sum -c --ignore-missing SHA256SUMS.txt # verifies ${artifact.filename}`
		)
		.join('\n\n');
}

export function releaseDownloadUrl(githubRepoUrl: string, filename: string): string {
	const base = githubRepoUrl.replace(/\/+$/, '');
	return `${base}/releases/download/${CURRENT_RELEASE_TAG}/${filename}`;
}

export function releasePageUrl(githubRepoUrl: string): string {
	const base = githubRepoUrl.replace(/\/+$/, '');
	return `${base}/releases/tag/${CURRENT_RELEASE_TAG}`;
}

export function githubBlobUrl(githubRepoUrl: string, path: string): string {
	const base = githubRepoUrl.replace(/\/+$/, '');
	return `${base}/blob/main/${path.replace(/^\/+/, '')}`;
}

export function githubTreeUrl(githubRepoUrl: string, path: string): string {
	const base = githubRepoUrl.replace(/\/+$/, '');
	return `${base}/tree/main/${path.replace(/^\/+/, '')}`;
}
