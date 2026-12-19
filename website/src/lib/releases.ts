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

export const CURRENT_RELEASE_TAG = 'v0.3.0-alpha.1';

export const RELEASE_ARTIFACTS: ReleaseArtifact[] = [
	{
		id: 'offline',
		nameEn: 'Strict Offline Edition (Debug Alpha)',
		nameNe: 'पूर्ण अफलाइन संस्करण (डिबग अल्फा)',
		badgeEn: 'Zero INTERNET permission',
		badgeNe: 'शून्य इन्टरनेट अनुमति',
		filename: 'akshar-v0.3.0-alpha.1-offline-debug.apk',
		sha256: 'fdaa9add2bd5ca6757a39d557041e3ff9ba2b304f831ef30a59db78297af4fcb',
		internetPermission: false,
		highlightsEn: [
			'CI-verified absence of android.permission.INTERNET and RECORD_AUDIO in merged manifest',
			'Wave 1 offline Nepali engine (x->छ/क्ष, morphology, trigrams, 95% seed spelling correction at 0% FAR)',
			'Consistent multi-layout keyboard height + Settings Height/Width/Layout Mode controls synced with Resize',
			'English & Romanized swipe typing, offline CLDR Nepali emoji search, handwriting, stylish text & offline phrase translation'
		],
		highlightsNe: [
			'मर्ज गरिएको म्यानिफेस्टमा INTERNET र RECORD_AUDIO अनुमति पूर्णतः अनुपस्थित (CI प्रमाणित)',
			'वेभ १ अफलाइन नेपाली इन्जिन (x->छ/क्ष, रूपविज्ञान, ट्राइग्राम र शून्य गलत अटोकरेक्ट)',
			'लेआउट बदल्दा स्थिर किबोर्ड उचाइ तथा सेटिङमा उचाइ/चौडाइ/मोड नियन्त्रण',
			'स्वाइप टाइपिङ, अफलाइन CLDR नेपाली इमोजी खोज, हस्तलेखन, शैलीकृत पाठ र अफलाइन वाक्यांश अनुवाद'
		]
	},
	{
		id: 'full',
		nameEn: 'Full Edition (Debug Alpha)',
		nameNe: 'पूर्ण संस्करण (डिबग अल्फा)',
		badgeEn: 'Optional connected features',
		badgeNe: 'ऐच्छिक जडित सुविधाहरू',
		filename: 'akshar-v0.3.0-alpha.1-full-debug.apk',
		sha256: '3ae3788165619b9782b165c87b02e7dd70c52384c8da1cee99b929ae0a8b2bf0',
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
