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

export interface ShowcaseGraphic {
	src: string;
	width: number;
	height: number;
	altEn: string;
	altNe: string;
	captionEn: string;
	captionNe: string;
}

export interface AndroidScreenshot {
	id: string;
	src: string;
	width: number;
	height: number;
	categoryEn: string;
	categoryNe: string;
	titleEn: string;
	titleNe: string;
	subtitleEn: string;
	subtitleNe: string;
	descEn: string;
	descNe: string;
	altEn: string;
	altNe: string;
}

export const HERO_COLLAGE_GRAPHIC: ShowcaseGraphic = {
	src: '/screenshots/akshar-collage.png',
	width: 1884,
	height: 1112,
	altEn:
		'Akshar Nepali keyboard on Android showing 7 real physical-device screenshots: Traditional Bakaman with Welcome setup, Romanized Nepali, Nepali Alphabet, Bikram Sambat Date utility, Nepali Quick Snippets, Quick Actions & Resize, and Emoji Picker',
	altNe:
		'एन्ड्रोइडमा अक्षर नेपाली किबोर्डका ७ वास्तविक स्क्रिनसटहरूको कोलाज: परम्परागत बकमान, रोमनाइज्ड नेपाली, नेपाली वर्णमाला, विक्रम संवत् मिति, नेपाली वाक्यांश, द्रुत उपकरण र इमोजी प्यानल',
	captionEn:
		'Real physical-device Android screenshots across layouts, Bikram Sambat utilities, quick snippets, resize controls, and offline emoji search.',
	captionNe:
		'वास्तविक एन्ड्रोइड उपकरणबाट खिचिएका लेआउट, विक्रम संवत् मिति, नेपाली वाक्यांश, साइज नियन्त्रण र अफलाइन इमोजी खोजका स्क्रिनसटहरू।'
};

export const LAYOUTS_STRIP_GRAPHIC: ShowcaseGraphic = {
	src: '/screenshots/akshar-layouts-strip.png',
	width: 1600,
	height: 650,
	altEn:
		'Three-panel Android screenshot strip comparing Akshar Traditional Bakaman, Romanized Nepali, and Direct Nepali Alphabet keyboard layouts side by side',
	altNe:
		'अक्षरका परम्परागत बकमान, रोमनाइज्ड नेपाली र प्रत्यक्ष नेपाली वर्णमाला किबोर्ड लेआउटको तीन-प्यानल वास्तविक एन्ड्रोइड तुलना',
	captionEn:
		'Switch instantly across Traditional Bakaman, Romanized Nepali, Direct Alphabet, Preeti mode, Unicode Phonetic, and English US with the bottom-row flag key.',
	captionNe:
		'तलको झण्डा कुञ्जीबाट परम्परागत बकमान, रोमनाइज्ड, वर्णमाला, प्रीति शैली, युनिकोड ध्वन्यात्मक र अङ्ग्रेजी लेआउट तुरुन्त बदल्नुहोस्।'
};

export const ANDROID_SCREENSHOTS: readonly AndroidScreenshot[] = [
	{
		id: 'bakaman',
		src: '/screenshots/akshar-bakaman.jpg',
		width: 923,
		height: 2000,
		categoryEn: 'Layout',
		categoryNe: 'लेआउट',
		titleEn: 'Traditional Bakaman + Welcome Home',
		titleNe: 'परम्परागत बकमान + स्वागत गृहपृष्ठ',
		subtitleEn: 'MPP/LTK 4-row Devanagari & companion setup',
		subtitleNe: 'MPP/LTK ४-पङ्क्ति देवनागरी र सेटअप',
		descEn:
			'Full 4-row Traditional Nepali Bakaman touch layout paired with Akshar companion settings (Languages & Layouts, Themes, Keyboard sizing, and Smartbar) plus one-tap flag switching.',
		descNe:
			'पूर्ण ४-पङ्क्ति परम्परागत नेपाली बकमान लेआउट र अक्षरको स्पष्ट सेटिङ गृहपृष्ठ (लेआउट, थिम, किबोर्ड साइज र स्मार्टबार) एक-ट्याप झण्डा स्विचसहित।',
		altEn: 'Real Android screenshot of Akshar Welcome screen with the Traditional Bakaman Nepali keyboard open',
		altNe: 'अक्षर स्वागत स्क्रिनमा परम्परागत बकमान नेपाली किबोर्ड खुलेको वास्तविक एन्ड्रोइड स्क्रिनसट'
	},
	{
		id: 'romanized',
		src: '/screenshots/akshar-romanized.jpg',
		width: 923,
		height: 2000,
		categoryEn: 'Layout',
		categoryNe: 'लेआउट',
		titleEn: 'Romanized Nepali',
		titleNe: 'रोमनाइज्ड नेपाली',
		subtitleEn: 'Offline phonetic typing (hamro -> हाम्रो)',
		subtitleNe: 'अफलाइन ध्वन्यात्मक टाइपिङ (hamro -> हाम्रो)',
		descEn:
			'Type naturally in English letters with offline Nepali syllable lattice + AKD1 binary lexicon, informal chat spellings (xa/cha/chha), swipe typing, and bilingual English preservation.',
		descNe:
			'अङ्ग्रेजी अक्षरमा सहजै टाइप गर्दा अफलाइन AKD1 शब्दकोश, च्याट हिज्जे (xa/cha/chha), स्वाइप टाइपिङ र अङ्ग्रेजी शब्द संरक्षणसहित शुद्ध नेपाली देवनागरी लेख्नुहोस्।',
		altEn: 'Real Android screenshot of Akshar Romanized Nepali keyboard layout on QWERTY keys',
		altNe: 'QWERTY कुञ्जीमा अक्षर रोमनाइज्ड नेपाली किबोर्ड लेआउटको वास्तविक एन्ड्रोइड स्क्रिनसट'
	},
	{
		id: 'alphabet',
		src: '/screenshots/akshar-alphabet.jpg',
		width: 923,
		height: 2000,
		categoryEn: 'Layout',
		categoryNe: 'लेआउट',
		titleEn: 'Nepali Alphabet (वर्णमाला)',
		titleNe: 'नेपाली वर्णमाला (Alphabet)',
		subtitleEn: 'Direct Devanagari consonants & vowels in order',
		subtitleNe: 'क्रमबद्ध प्रत्यक्ष देवनागरी व्यञ्जन र स्वर',
		descEn:
			'Ordered Varnamala key layout (क ख ग घ ...) designed for learners, elders, and occasional Nepali typists who prefer alphabetical Devanagari keys with consistent keyboard height.',
		descNe:
			'नयाँ प्रयोगकर्ता, विद्यार्थी र वर्णमाला क्रम मन पराउनेहरूका लागि क ख ग घ क्रमबद्ध प्रत्यक्ष देवनागरी किबोर्ड लेआउट।',
		altEn: 'Real Android screenshot of Akshar Direct Nepali Alphabet (Varnamala) keyboard layout',
		altNe: 'अक्षर प्रत्यक्ष नेपाली वर्णमाला किबोर्ड लेआउटको वास्तविक एन्ड्रोइड स्क्रिनसट'
	},
	{
		id: 'bs-date',
		src: '/screenshots/akshar-bs-date.jpg',
		width: 923,
		height: 2000,
		categoryEn: 'Nepali Utility',
		categoryNe: 'नेपाली उपकरण',
		titleEn: 'Bikram Sambat Date (मिति)',
		titleNe: 'विक्रम संवत् मिति उपकरण',
		subtitleEn: '1-tap BS / AD Nepali date insertion',
		subtitleNe: 'एक ट्यापमा वि.सं. / इ.सं. मिति राख्नुहोस्',
		descEn:
			'Insert today, previous, or next dates in Nepali Devanagari (२०८३ पुस ४), weekday format, numeric BS (२०८३/०९/०४), English BS, or ISO AD right inside any chat or form - 100% offline.',
		descNe:
			'कुनै पनि च्याट वा फारममा आज, हिजो वा भोलिको मिति नेपाली देवनागरी (२०८३ पुस ४), बारसहित, अङ्क वा इ.सं. स्वरूपमा एकै ट्यापमा अफलाइन राख्नुहोस्।',
		altEn: 'Real Android screenshot of Akshar Bikram Sambat Date utility panel showing BS and AD date chips',
		altNe: 'वि.सं. र इ.सं. मिति चिपहरू देखिने अक्षर विक्रम संवत् मिति उपकरणको वास्तविक एन्ड्रोइड स्क्रिनसट'
	},
	{
		id: 'snippets',
		src: '/screenshots/akshar-snippets.jpg',
		width: 923,
		height: 2000,
		categoryEn: 'Nepali Utility',
		categoryNe: 'नेपाली उपकरण',
		titleEn: 'Nepali Quick Snippets (वाक्यांश)',
		titleNe: 'नेपाली द्रुत वाक्यांश',
		subtitleEn: 'Greetings, formal phrases & festival wishes',
		subtitleNe: 'अभिवादन, आदरार्थी र पर्व शुभकामना',
		descEn:
			'One-tap categorized Nepali phrases across अभिवादन (Greetings), आदरार्थी (Honorifics), निवेदन/पत्र (Formal letters), प्रशासनिक (Administrative), and चिह्न/प्रतीक (Symbols).',
		descNe:
			'अभिवादन, आदरार्थी, निवेदन/पत्र, प्रशासनिक र चिह्न/प्रतीक वर्गमा व्यवस्थित नेपाली वाक्यांशहरू एकै ट्यापमा टाइप गर्नुहोस्।',
		altEn: 'Real Android screenshot of Akshar Nepali Quick Snippets panel with greeting and festival chips',
		altNe: 'अभिवादन र शुभकामना वाक्यांश चिपहरू देखिने अक्षर नेपाली वाक्यांश प्यानलको वास्तविक स्क्रिनसट'
	},
	{
		id: 'quick-actions',
		src: '/screenshots/akshar-quick-actions.jpg',
		width: 923,
		height: 2000,
		categoryEn: 'Productivity',
		categoryNe: 'उत्पादकता',
		titleEn: 'Quick Actions & Resize Overflow',
		titleNe: 'द्रुत उपकरण र साइज नियन्त्रण',
		subtitleEn: 'Undo, Redo, Floating, Resize & One-handed',
		subtitleNe: 'Undo, Redo, Floating, Resize र One-handed',
		descEn:
			'Reach Undo, Redo, Settings, Floating keyboard, live interactive Resize (synced with Settings -> Keyboard -> Layout & Sizing), and One-handed mode from the Smartbar overflow.',
		descNe:
			'स्मार्टबारबाट Undo, Redo, सेटिङ, Floating किबोर्ड, प्रत्यक्ष Resize (Settings -> Keyboard -> Layout & Sizing सँग समन्वयित) र One-handed मोड तुरुन्त खोल्नुहोस्।',
		altEn: 'Real Android screenshot of Akshar Quick Actions overflow panel showing Undo, Redo, Settings, Floating, Resize, and One-handed buttons',
		altNe: 'Undo, Redo, Settings, Floating, Resize र One-handed बटनहरू देखिने अक्षर द्रुत उपकरण प्यानलको स्क्रिनसट'
	},
	{
		id: 'emoji',
		src: '/screenshots/akshar-emoji.jpg',
		width: 923,
		height: 2000,
		categoryEn: 'Expressive',
		categoryNe: 'अभिव्यक्ति',
		titleEn: 'Emoji Picker & Offline Nepali Search',
		titleNe: 'इमोजी प्यानल र अफलाइन नेपाली खोज',
		subtitleEn: 'Full emoji panel with CLDR v48 Nepali keywords',
		subtitleNe: 'CLDR v48 नेपाली किवर्डसहित पूर्ण इमोजी प्यानल',
		descEn:
			'Browse categorized emojis and search 267 emojis offline using Devanagari, Romanized Nepali, or English keywords powered by bundled Unicode CLDR v48 annotations - zero cloud lookups.',
		descNe:
			'वर्गीकृत इमोजी छान्नुहोस् र इन्टरनेट बिना नै देवनागरी, रोमनाइज्ड वा अङ्ग्रेजी शब्दबाट Unicode CLDR v48 नेपाली इमोजी खोज्नुहोस्।',
		altEn: 'Real Android screenshot of Akshar Emoji Picker panel with category tabs and search icon',
		altNe: 'इमोजी वर्ग र खोज आइकनसहित अक्षर इमोजी प्यानलको वास्तविक एन्ड्रोइड स्क्रिनसट'
	}
];
