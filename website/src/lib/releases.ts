export interface ReleaseArtifact {
	id: 'offline' | 'full';
	nameEn: string;
	nameNe: string;
	badgeEn: string;
	badgeNe: string;
	filename: string;
	sha256: string;
	internetPermission: boolean;
	highlightsEn: string[];
	highlightsNe: string[];
}

export const CURRENT_RELEASE_TAG = 'v0.4.0-alpha.1';

export const RELEASE_ARTIFACTS: ReleaseArtifact[] = [
	{
		id: 'offline',
		nameEn: 'Strict Offline Edition (Debug Alpha)',
		nameNe: 'पूर्ण अफलाइन संस्करण (डिबग अल्फा)',
		badgeEn: 'Zero INTERNET permission',
		badgeNe: 'शून्य इन्टरनेट अनुमति',
		filename: 'akshar-v0.4.0-alpha.1-offline-debug.apk',
		sha256: '28c8edf85a0e477d3317b3e74fa4b1def3e6bdb0937cdcb4d676d34c359cd649',
		internetPermission: false,
		highlightsEn: [
			'CI-verified absence of android.permission.INTERNET and RECORD_AUDIO in merged manifest',
			'Compact AKD1 v1 binary Nepali lexicon (69% lower engine heap, 604 ms cold start, O(1) phonetic autocorrect at 0% FAR)',
			'Community-requested Nepali - Unicode Phonetic layout (ट ◌ौ ◌े र त य) + visual layout preview cards in Settings',
			'Consistent multi-layout keyboard height, swipe typing, offline CLDR Nepali emoji search, handwriting & Clear learned typing data'
		],
		highlightsNe: [
			'मर्ज गरिएको म्यानिफेस्टमा INTERNET र RECORD_AUDIO अनुमति पूर्णतः अनुपस्थित (CI प्रमाणित)',
			'कम्प्याक्ट AKD1 v1 बाइनरी नेपाली शब्दकोश (६९% कम मेमोरी, छिटो सुरुवात र शून्य गलत अटोकरेक्ट)',
			'समुदाय अनुरोधित नेपाली - युनिकोड ध्वन्यात्मक लेआउट (ट ◌ौ ◌े र त य) र सेटिङमा दृश्य लेआउट पूर्वावलोकन',
			'स्थिर किबोर्ड उचाइ, स्वाइप टाइपिङ, अफलाइन CLDR नेपाली इमोजी खोज र सिकेको डेटा मेटाउने नियन्त्रण'
		]
	},
	{
		id: 'full',
		nameEn: 'Full Edition (Debug Alpha)',
		nameNe: 'पूर्ण संस्करण (डिबग अल्फा)',
		badgeEn: 'Optional connected features',
		badgeNe: 'ऐच्छिक जडित सुविधाहरू',
		filename: 'akshar-v0.4.0-alpha.1-full-debug.apk',
		sha256: '806d123e0706cbcad27d4c8b2d0e6565689c4ef72520e14f1292760ded4a2306',
		internetPermission: true,
		highlightsEn: [
			'Includes everything in Strict Offline Edition plus optional connected capabilities',
			'Voice typing (ne-NP & en via system SpeechRecognizer) strictly on user tap - disabled by default',
			'Optional on-device handwriting & translation modules isolated from core typing',
			'Zero ads, zero trackers, zero background telemetry, zero keystroke uploads'
		],
		highlightsNe: [
			'पूर्ण अफलाइन संस्करणका सबै सुविधाका साथ ऐच्छिक जडित सुविधाहरू',
			'भ्वाइस टाइपिङ (नेपाली र अङ्ग्रेजी) प्रयोगकर्ताले थिच्दा मात्र सक्रिय - स्वतः बन्द',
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
		.map((artifact) => `sha256sum ${artifact.filename}\n# Expected: ${artifact.sha256}`)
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
