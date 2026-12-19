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

export const CURRENT_RELEASE_TAG = 'v0.2.0-alpha.1';

export const RELEASE_ARTIFACTS: ReleaseArtifact[] = [
	{
		id: 'offline',
		nameEn: 'Strict Offline Edition (Debug Alpha)',
		nameNe: 'पूर्ण अफलाइन संस्करण (डिबग अल्फा)',
		badgeEn: 'Zero INTERNET permission',
		badgeNe: 'शून्य इन्टरनेट अनुमति',
		filename: 'akshar-v0.2.0-alpha.1-offline-debug.apk',
		sha256: 'eaacc80c88fb4424d04a2ce7c926e95a13597957c32d0b6e9943f1b11dfb82fd',
		internetPermission: false,
		highlightsEn: [
			'CI-verified absence of android.permission.INTERNET in merged manifest',
			'Zero proprietary SDKs - built for privacy-first & F-Droid-aligned distribution',
			'Full Traditional Bakaman, Preeti-style mode, Romanized Nepali, Direct Alphabet & English QWERTY',
			'100% on-device Devanagari composition, offline predictions, clipboard & Bikram Sambat utilities'
		],
		highlightsNe: [
			'मर्ज गरिएको म्यानिफेस्टमा android.permission.INTERNET पूर्ण रूपमा अनुपस्थित (CI प्रमाणित)',
			'कुनै प्रोप्राइटरी SDK बिना - गोपनीयता-केन्द्रित र F-Droid अनुकूल निर्माण',
			'परम्परागत बकमान, प्रीति शैली, रोमनाइज्ड नेपाली, प्रत्यक्ष वर्णमाला र अङ्ग्रेजी QWERTY',
			'पूर्ण अफलाइन देवनागरी संयोजन, शब्द सुझाव, क्लिपबोर्ड र विक्रम संवत् उपकरण'
		]
	},
	{
		id: 'full',
		nameEn: 'Full Edition (Debug Alpha)',
		nameNe: 'पूर्ण संस्करण (डिबग अल्फा)',
		badgeEn: 'Optional connected features',
		badgeNe: 'ऐच्छिक जडित सुविधाहरू',
		filename: 'akshar-v0.2.0-alpha.1-full-debug.apk',
		sha256: '1b96d7b724f0be165faea09d5e6f9fc96ab6696dec7cd287424c2c71e1cef5fd',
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
