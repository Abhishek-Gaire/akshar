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

export interface PlayClosedTestingConfig {
	active: boolean;
	packageId: string;
	edition: 'offline';
	formUrl: string;
	optInUrl: string;
	storeUrl: string;
}

export const CURRENT_RELEASE_TAG = 'v0.7.0-alpha.1';

export const PLAY_CLOSED_TESTING: PlayClosedTestingConfig = {
	active: true,
	packageId: 'org.projectakshar.keyboard',
	edition: 'offline',
	formUrl: 'https://forms.gle/YvtEwjhJ9dVjb53t5',
	optInUrl: 'https://play.google.com/apps/testing/org.projectakshar.keyboard',
	storeUrl: 'https://play.google.com/store/apps/details?id=org.projectakshar.keyboard'
};

export const RELEASE_ARTIFACTS: ReleaseArtifact[] = [
	{
		id: 'offline',
		nameEn: 'Strict Offline Edition (Signed Release Alpha)',
		nameNe: 'पूर्ण अफलाइन संस्करण (हस्ताक्षरित अल्फा)',
		badgeEn: 'Zero INTERNET permission',
		badgeNe: 'शून्य इन्टरनेट अनुमति',
		filename: 'akshar-v0.7.0-alpha.1-offline-release.apk',
		sha256: '3b0444b711404f13be0af859d0b9a381a424ac168e4809c4bf4253b288d3c01f',
		internetPermission: false,
		highlightsEn: [
			'Permanently signed org.projectakshar.keyboard APK matching Google Play with CI-verified zero INTERNET & zero RECORD_AUDIO',
			'Redesigned Miti (BS Date) & Wakyansa (Snippets) panels, live visual Theme Preview cards & Emoji-first Smartbar',
			'Post-Setup Interactive Quick Guide (EN + NE), whisper-subtle अक्षर / AKSHAR Spacebar watermark & distinct 🇳🇵प Preeti badge',
			'Fixed long-press Enter (Shift+Enter) double-firing + single-pass offline Nepali context ranking on 136,940-word AKD1 lexicon'
		],
		highlightsNe: [
			'Google Play सँग मिल्ने स्थायी हस्ताक्षरित org.projectakshar.keyboard APK - शून्य INTERNET र शून्य RECORD_AUDIO (CI प्रमाणित)',
			'नयाँ डिजाइनको मिति (वि.सं.) र वाक्यांश प्यानल, प्रत्यक्ष थिम पूर्वावलोकन कार्ड र इमोजी-प्रथम स्मार्टबार',
			'सेटअपपछिको अन्तरक्रियात्मक द्रुत गाइड, सूक्ष्म अक्षर / AKSHAR स्पेसबार र छुट्टै 🇳🇵प प्रीति ब्याज',
			'Enter लामो थिच्दा Shift+Enter दोहोरिने समस्या समाधान र १,३६,९४० शब्दको AKD1 अफलाइन सन्दर्भ सुधार'
		]
	},
	{
		id: 'full',
		nameEn: 'Full Edition (Signed Release Alpha)',
		nameNe: 'पूर्ण संस्करण (हस्ताक्षरित अल्फा)',
		badgeEn: 'Optional Voice Typing (RECORD_AUDIO)',
		badgeNe: 'ऐच्छिक भ्वाइस टाइपिङ (RECORD_AUDIO)',
		filename: 'akshar-v0.7.0-alpha.1-full-release.apk',
		sha256: '63da9252b0d0480e2129603d38a593b2fc9069759b92d877ea969fafa0741d00',
		internetPermission: true,
		highlightsEn: [
			'Includes everything in Strict Offline Edition (org.projectakshar.keyboard) plus optional in-IME Voice Typing (RECORD_AUDIO, blocked in password fields)',
			'Redesigned Miti/Wakyansa utilities, live visual Theme Previews, Post-Setup Quick Guide & subtle अक्षर / AKSHAR Spacebar',
			'Fixed long-press Enter (Shift+Enter) double-firing, ZWJ/ZWNJ joiner key & reproducible CycloneDX 1.5 SBOMs',
			'Zero ads, zero trackers, zero background telemetry, zero keystroke uploads'
		],
		highlightsNe: [
			'पूर्ण अफलाइन संस्करणका सबै सुविधाका साथ ऐच्छिक भ्वाइस टाइपिङ (RECORD_AUDIO, पासवर्ड फिल्डमा बन्द)',
			'नयाँ मिति/वाक्यांश उपकरण, प्रत्यक्ष थिम पूर्वावलोकन, द्रुत गाइड र सूक्ष्म अक्षर / AKSHAR स्पेसबार',
			'Shift+Enter दोहोरिने समस्या समाधान, ZWJ/ZWNJ कुञ्जी र CycloneDX 1.5 SBOM',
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
