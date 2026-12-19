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
 * Curated starter lexicon, informal chat aliases, bigrams, and English code-switch vocabulary
 * for the Akshar browser Romanized Nepali playground.
 *
 * Parity-aligned with Akshar's core KMP linguistic rules.
 */

import {
	ZWJ,
	looseKey,
	looseKeysForQuery,
	normalizeDevanagari,
	romanizeDevanagari,
	similarity,
	skeleton
} from './phonetics';

export interface LexiconEntry {
	word: string;
	frequency: number;
	aliases: string[];
}

export interface RomanMatch {
	entry: LexiconEntry;
	quality: number;
	explicitAlias: boolean;
	autoExact: boolean;
}

const RAW_ENTRIES = `
# Pronouns, postpositions, particles & discourse
म 980 ma
मलाई 900 malai malaai
मेरो 950 mero
मेरा 600 mera
मेरी 500 meri
हामी 900 hami haami
हामीलाई 650 hamilai
हाम्रो 900 hamro
तिमी 880 timi
तिमीलाई 650 timilai
तिम्रो 850 timro
तपाईं 920 tapai tapain tapaai tapaain tapaii
तपाईंको 800 tapaiko tapainko
तपाईंलाई 700 tapailai tapainlai
हजुर 800 hajur
ऊ 700 u uu
उनी 800 uni
उनको 750 unko
उहाँ 750 uha uhan
मैले 800 maile
हामीले 600 hamile
तिमीले 600 timile
तपाईंले 650 tapaile tapainle
यो 950 yo
त्यो 900 tyo
यहाँ 800 yaha yahan
त्यहाँ 780 tyaha tyahan
कहाँ 780 kaha kahan
जहाँ 600 jaha jahan
आफ्नो 750 aafno afno
सबै 850 sabai
केही 700 kehi
कुनै 650 kunai
अरू 650 aru
अर्को 650 arko
पनि 920 pani
तर 880 tara
अनि 900 ani
र 950 ra
वा 700 wa va
कि 750 ki
पो 600 po
नै 850 nai
त 800 ta
लागि 800 lagi laagi
बारे 600 bare baare
साथ 700 sath saath
संग 700 sanga
सँग 750 sanga
माथि 700 mathi maathi
तल 650 tala
भित्र 650 bhitra
बाहिर 650 bahira baahira
अगाडि 650 agadi agaadi
पछाडि 600 pachhadi pachadi
पहिले 700 pahile paile
पछि 780 pachhi pachi paxi
लाई 840 lai laai
बाट 840 bata baata
ले 820 le
मा 820 maa
देखि 780 dekhi
सम्म 780 samma
तिर 740 tira
हरू 760 haru

# Core copula & chat spellings
छ 990 chha cha xa
छु 920 chhu chu xu
छन् 860 chhan chan xan
छौ 700 chhau chau xau
छौं 720 chhaun chaun xaun
छैन 940 chhaina chaina xaina
छैनन् 650 chhainan chainan xainan
थियो 900 thiyo
थिए 780 thiye thie
थिएँ 700 thien thiyen
थिएन 720 thiyena thiena
हो 960 ho
होइन 880 hoina haina
होला 780 hola
हुन्छ 950 hunchha huncha hunxa
हुनुहुन्छ 800 hunuhunchha hunuhuncha hunuhunxa
हुँदैन 780 hudaina hundaina
भयो 900 bhayo vayo
भएन 760 bhayena bhaena vayena
भए 700 bhaye bhae
भएको 820 bhayeko bhaeko vayeko
हुने 750 hune
हुन 700 huna

# High-frequency verbs
गर्नु 750 garnu
गर्न 780 garna
गर्छु 860 garchhu garchu garxu
गर्छ 840 garchha garcha garxa
गर्छन् 650 garchhan garchan garxan
गर्दै 650 gardai
गर्दैन 600 gardaina
गर्~यो 780 garyo
गरे 680 gare
गरेको 780 gareko
गर्ने 780 garne
गर्नुहोस् 760 garnuhos garnuhosh
गर्नुहुन्छ 650 garnuhunchha garnuhuncha
गरिदिनु 550 garidinu
गरिदिनुहोस् 600 garidinuhos
गर्नुपर्छ 720 garnuparchha garnuparcha garnuparxa
जानु 700 janu jaanu
जान 760 jaana jana
जान्छु 860 janchhu janchu janxu jaanchhu jaanchu
जान्छ 760 janchha jancha janxa
जान्छन् 550 janchhan janchan janxan
जाँदै 550 jadai jaandai
गयो 760 gayo
गएँ 600 gaen gayen
गए 650 gaye gae
गएको 700 gaeko gayeko
जाने 680 jane jaane
जानुहोस् 600 januhos
आउनु 680 aaunu aunu
आउन 700 aauna auna
आउँछु 760 aauchhu aunchhu aauchu auchu aunchu aauxu auxu
आउँछ 740 aauchha aunchha auchha aucha aauxa auxa
आउँदै 550 aaudai audai
आयो 760 aayo ayo
आए 650 aaye aae
आएको 700 aaeko aayeko
आउने 680 aaune aune
आउनुहोस् 640 aaunuhos aunuhos
खानु 600 khanu khaanu
खान 660 khana khaana
खान्छु 700 khanchhu khanchu khanxu
खान्छ 620 khanchha khancha khanxa
खायो 640 khayo khaayo
खाएको 700 khayeko khaeko khaayeko
खाना 780 khana khaana
खानुभयो 650 khanubhayo khaanubhayo
पिउनु 700 piunu
पिउने 760 piune
पिउँछु 700 piunchhu piunchu piuxu
पिउँछ 680 piunchha piuncha piuxa
पियो 660 piyo
भन्नु 600 bhannu vannu
भने 750 bhane vane
भन्यो 650 bhanyo vanyo
भन्छु 680 bhanchhu bhanchu bhanxu vanchhu vanchu vanxu
भन्छ 660 bhanchha bhancha bhanxa vanchha vancha vanxa
भन्नुहोस् 640 bhannuhos vannuhos
दिनु 640 dinu
दिनुहोस् 680 dinuhos
दिन्छु 660 dinchhu dinchu dinxu
दिन्छ 720 dinchha dincha dinxa
दियो 620 diyo
लिनु 580 linu
लिन्छु 640 linchhu linchu linxu
लिन्छ 660 linchha lincha linxa
लियो 600 liyo
मिल्नु 640 milnu
मिल्छ 740 milchha milcha milxa
मिल्छु 640 milchhu milchu milxu
मिल्यो 680 milyo
पर्छ 780 parchha parcha parxa
पर्~यो 680 paryo
पर्दैन 620 pardaina
सक्छ 720 sakchha sakcha sakxa
सक्छु 720 sakchhu sakchu sakxu
सक्दैन 620 sakdaina
सक्यो 620 sakyo
लाग्छ 740 lagchha lagcha lagxa laagchha laagcha laagxa
लाग्यो 680 lagyo laagyo
बस्नु 620 basnu
बस्छु 640 baschhu baschu basxu
बस्छ 660 baschha bascha basxa
बस्यो 580 basyo
हेर्नु 620 hernu
हेर्छु 620 herchhu herchu herxu
हेर्छ 660 herchha hercha herxa
हेर्नुहोस् 640 hernuhos
पढ्नु 620 padhnu
पढ्छु 640 padhchhu padhchu padhxu
पढ्छ 660 padhchha padhcha padhxa
पढ्दै 680 padhdai
लेख्नु 620 lekhnu
लेख्छु 620 lekhchhu lekhchu lekhxu
लेख्छ 640 lekhchha lekhcha lekhxa
बोल्नु 620 bolnu
बोल्छु 600 bolchhu bolchu bolxu
बोल्छ 640 bolchha bolcha bolxa
बुझ्नु 600 bujhnu
बुझें 580 bujhe bujhen
बुझ्छु 620 bujhchhu bujhchu bujhxu
बुझ्छ 640 bujhchha bujhcha bujhxa
देख्छ 640 dekhchha dekhcha dekhxa
देख्छु 620 dekhchhu dekhchu dekhxu
सुन्छ 620 sunchha suncha sunxa
सुन्छु 620 sunchhu sunchu sunxu
खेल्छ 620 khelchha khelcha khelxa
खेल्छु 620 khelchhu khelchu khelxu
राख्छ 620 rakhchha rakhcha rakhxa
राख्छु 620 rakhchhu rakhchu rakhxu
पुग्छ 640 pugchha pugcha pugxa
चल्छ 640 chalchha chalcha chalxa
भेट्नु 580 bhetnu vetnu
भेटौंला 600 bhetaula bhetaunla vetaula
भेटौं 550 bhetaun bhetau

# Questions, time, adjectives & everyday conversation
के 950 ke k
को 820 ko
कुन 760 kun
कस्तो 880 kasto
कति 820 kati
किन 850 kina
कहिले 760 kahile kaile
कसरी 780 kasari
आज 920 aaja aja
भोलि 860 bholi voli
हिजो 820 hijo
अहिले 860 ahile aile
अलि 800 ali
अलिकति 650 alikati
धेरै 900 dherai
थोरै 680 thorai
एकदम 740 ekdam ekdum
ढिला 760 dhila dhilo
छिटो 740 chhito chito xito
राम्रो 920 ramro raamro
नराम्रो 720 naramro naraamro
ठीक 820 thik theek
ठिक 740 thik
सन्चै 820 sanchai sancho
खुसी 760 khusi khushi
दुःख 680 dukha dukkha
माया 820 maya maaya
नयाँ 820 naya nayaa nayaan
पुरानो 700 purano puraano
ठूलो 760 thulo thoolo
सानो 760 sano saano
मिठो 740 mitho meetho
चिसो 680 chiso
तातो 680 tato taato
सजिलो 720 sajilo
गाह्रो 720 gahro gaaro garo
नमस्ते 960 namaste namastey
नमस्कार 880 namaskar namaskaar
धन्यवाद 940 dhanyabad dhanyawad dhanyavaad dhanyabaad
माफ 760 maaf maf
स्वागत 780 swagat swaagat
शुभकामना 780 shubhakamana subhakamana
बधाई 720 badhai badhaai
कृपया 740 kripaya
थाहा 820 thaha thaaha thaa
कुरा 820 kura kuraa
काम 860 kam kaam
कम 800 kam
नाम 900 naam nam
राम 840 ram raam
सीता 720 sita seeta
हरि 720 hari
गीता 700 gita geeta
सफा 720 safa sapha
गिलास 680 gilas gilaas
घर 920 ghar
देश 880 desh des
मान्छे 820 manchhe manche manxe
साथी 840 sathi saathi
परिवार 780 pariwar parivar paribar
आमा 840 aama ama
बुवा 760 buwa buba buva
बाबा 740 baba baaba
दाइ 760 dai daai
दिदी 760 didi didii
भाइ 740 bhai bhaai
बहिनी 720 bahini baini
छोरा 680 chhora chora
छोरी 680 chhori chori
पानी 840 pani paani
भात 760 bhat bhaat
चिया 800 chiya chiyaa
किताब 760 kitab kitaab
कलम 720 kalam
पुस्तक 720 pustak
पुस्तकालय 660 pustakalaya pustakaalaya
पाठशाला 620 pathshala paathshala
कारखाना 620 karkhana kaarkhana
स्कुल 740 skul
कलेज 700 kalej
अफिस 700 aphis
बजार 760 bajar bajaar bazar
समय 820 samaya samay
दिन 840 din
रात 760 rat raat
बिहान 780 bihana bihan
बेलुका 720 beluka
वर्ष 780 barsha varsha barsa
महिना 740 mahina
हप्ता 700 hapta
भाषा 860 bhasha bhasa bhaasha
नेपाली 940 nepali nepaali
अक्षर 900 akshar axar akshyar
साहित्य 760 sahitya saahitya
शिक्षा 800 shiksha siksha sikxa shikxa shikhya
शिक्षक 720 shikshak sikshak sikxak shikxak
क्षेत्र 780 kshetra xetra
क्षमा 760 kshama kshamaa xama xamaa
लक्ष्मी 760 lakshmi laxmi laxmee
परीक्षा 780 pariksha parikshaa parikxa parikxaa
रक्षा 720 raksha rakxa
दक्षिण 720 dakshin dakxin
पक्ष 720 paksha pakxa
समीक्षा 700 samiksha samikxa
प्रतीक्षा 700 pratiksha pratikxa
क्षमता 700 kshamata xamata
संस्कृति 760 sanskriti
कार्यक्रम 780 karyakram kaaryakram
स्वतन्त्रता 740 swatantrata swatantrataa
सरकार 800 sarkar sarkaar
जनता 760 janata janta
समाचार 760 samachar samaachaar
सहयोग 760 sahayog
जानकारी 760 jankari jaankari
ध्यान 740 dhyan dhyaan
कृषि 740 krishi
दृष्टि 720 drishti
सुन्दर 760 sundar
मन 800 man mann
भोक 700 bhok
निद्रा 660 nidra
फेरि 780 pheri feri
पक्कै 680 pakkai
जन्मदिनको 640 janmadinko
हार्दिक 680 hardik haardik
मङ्गलवार 500 mangalbar mangalwar
बुधवार 500 budhabar budhawar
बिहीवार 500 bihibar bihivar
शुक्रवार 500 shukrabar shukrawar
शनिवार 520 shanibar shaniwar
आइतवार 520 aitabar aitawar
सोमवार 520 sombar somwar

# Nepal Geography & Places
नेपाल 960 nepal nepaal
काठमाडौँ 910 kathmandu kathmadau kathmandau kathmaadau kathmaandu kathmandoo ktm
काठमाडौं 860 kathmandu kathmadau kathmandau
पोखरा 820 pokhara pokharaa
ललितपुर 740 lalitpur
भक्तपुर 740 bhaktapur
विराटनगर 720 biratnagar biraatnagar
लुम्बिनी 760 lumbini
चितवन 720 chitwan chitawan
जनकपुर 700 janakpur
धरान 680 dharan
बुटवल 680 butwal butawal
हेटौंडा 640 hetauda hetaunda
नेपालगन्ज 640 nepalgunj nepalganj
धनकुटा 660 dhankuta
इलाम 680 ilam ilaam
झापा 680 jhapa jhaapa
बागमती 700 bagmati baagmati
गण्डकी 680 gandaki
कर्णाली 680 karnali karnaali
कोशी 680 koshi kosi
मधेश 680 madhesh madhes
सुदूरपश्चिम 660 sudurpashchim sudurpaschim
सगरमाथा 820 sagarmatha sagarmaathaa
हिमालय 780 himalaya himaalaya
भन्ज्याङ 720 bhanjyang bhanjyaang
मुस्ताङ 680 mustang mustaang
सोलुखुम्बु 640 solukhumbu
अन्नपूर्ण 700 annapurna
त्रिशूली 640 trishuli trisuli
`;

const RAW_BIGRAMS = `
मेरो नाम 100
मेरो देश 85
मेरो घर 85
मेरो साथी 70
मेरो परिवार 60
मेरो काम 95
तिम्रो काम 85
हाम्रो काम 85
तपाईंको काम 85
राम्रो काम 85
नयाँ काम 85
ठूलो काम 80
सानो काम 80
आज काम 80
काम छ 80
काम गर्छु 85
काम हुन्छ 85
धेरै कम 95
अलि कम 85
एकदम कम 85
थोरै कम 80
समय कम 85
पिउने पानी 95
चिसो पानी 90
तातो पानी 85
सफा पानी 85
खाने पानी 90
गिलास पानी 85
पानी पिउँछु 85
पानी पर्छ 80
म पनि 90
हामी पनि 85
तिमी पनि 85
तपाईं पनि 85
उनी पनि 80
यो पनि 85
त्यो पनि 80
आज पनि 80
भोलि पनि 80
अहिले पनि 80
फेरि पनि 80
केही पनि 85
तपाईंको नाम 100
तपाईंलाई कस्तो 70
तपाईं कस्तो 70
तिम्रो नाम 90
हाम्रो देश 90
के छ 100
के हो 80
के भयो 80
के गर्दै 70
कस्तो छ 100
कस्तो हुनुहुन्छ 65
सन्चै छ 90
सन्चै हुनुहुन्छ 80
ठीक छ 100
राम्रो छ 90
म घर 70
म जान्छु 80
म खान्छु 60
म गर्छु 70
म आउँछु 60
घर जान्छु 100
खाना खान्छु 80
खाना खानुभयो 90
धेरै धन्यवाद 100
धेरै राम्रो 80
अलि ढिला 75
ढिला हुन्छ 80
ढिला भयो 65
थाहा छ 85
थाहा छैन 95
मलाई थाहा 85
माफ गर्नुहोस् 100
नेपाली भाषा 80
नेपाल सरकार 80
फेरि भेटौंला 80
हार्दिक शुभकामना 75
`;

export const ENGLISH_CODE_SWITCH_WORDS: ReadonlySet<string> = new Set(
	`
	office meeting email mail gmail document documents website web update updates upgrade phone mobile
	message messages sms school college university campus computer laptop internet wifi app apps
	link video videos photo photos file files ok okay thanks thank thankyou sorry please hello hi
	hey bye goodbye yes no good nice bro sir madam check send call time date project code server
	online offline facebook google youtube instagram tiktok twitter whatsapp viber messenger zoom
	password login logout account username profile settings setting download upload share
	post comment like likes group chat status story reel busy free cool super great awesome best
	happy sad ready done wait late fast slow news model version admin user support review task
	deadline budget invoice payment order delivery market shop price offer sale ticket class exam
	result report team boss manager job work company party birthday weekend plan idea problem
	system data software hardware network database backup screen keyboard mouse printer charger
	battery camera selfie hotel restaurant menu coffee juice cake pizza burger tv radio movie
	music song bank atm card cash dear friend friends welcome morning night
	congratulations congrats anyway actually basically seriously really maybe sure fine
	android ios github linux docker privacy keyboard alpha beta release contact visit
	`
		.trim()
		.split(/\s+/)
		.filter(Boolean)
);

export class NepaliLexicon {
	private readonly byWord = new Map<string, LexiconEntry>();
	private readonly entries: LexiconEntry[] = [];
	private readonly romanization = new Map<string, string>();
	private readonly looseKeysByWord = new Map<string, string[]>();
	private readonly looseIndex = new Map<string, LexiconEntry[]>();
	private readonly skeletonIndex = new Map<string, LexiconEntry[]>();
	private readonly bigrams = new Map<string, Map<string, number>>();

	constructor(rawEntries: string, rawBigrams: string) {
		const merged = new Map<string, LexiconEntry>();

		for (const rawLine of rawEntries.split('\n')) {
			const line = rawLine.trim();
			if (!line || line.startsWith('#')) continue;
			const parts = line.split(/\s+/);
			const word = normalizeDevanagari(parts[0].replaceAll('~', ZWJ));
			if (!word) continue;
			const frequency = Math.min(1000, Math.max(1, Number.parseInt(parts[1] ?? '100', 10) || 100));
			const aliases = parts.slice(2).map((a) => a.toLowerCase());
			const prev = merged.get(word);
			if (!prev) {
				merged.set(word, { word, frequency, aliases });
			} else {
				const aliasSet = new Set([...prev.aliases, ...aliases]);
				merged.set(word, {
					word,
					frequency: Math.max(prev.frequency, frequency),
					aliases: [...aliasSet]
				});
			}
		}

		this.entries = [...merged.values()].sort(
			(a, b) => b.frequency - a.frequency || a.word.localeCompare(b.word)
		);

		for (const entry of this.entries) {
			this.byWord.set(entry.word, entry);
			const rom = romanizeDevanagari(entry.word);
			this.romanization.set(entry.word, rom);

			const keys = Array.from(
				new Set([rom, ...entry.aliases].map((v) => looseKey(v)).filter((k) => k.length > 0))
			);
			this.looseKeysByWord.set(entry.word, keys);

			for (const k of keys) {
				const list = this.looseIndex.get(k);
				if (list) {
					list.push(entry);
				} else {
					this.looseIndex.set(k, [entry]);
				}

				const sk = skeleton(k);
				const skList = this.skeletonIndex.get(sk);
				if (skList) {
					if (skList[skList.length - 1] !== entry) skList.push(entry);
				} else {
					this.skeletonIndex.set(sk, [entry]);
				}
			}
		}

		for (const rawLine of rawBigrams.split('\n')) {
			const line = rawLine.trim();
			if (!line || line.startsWith('#')) continue;
			const parts = line.split(/\s+/);
			if (parts.length < 2) continue;
			const prev = normalizeDevanagari(parts[0].replaceAll('~', ZWJ));
			const next = normalizeDevanagari(parts[1].replaceAll('~', ZWJ));
			const weight = Math.min(100, Math.max(1, Number.parseInt(parts[2] ?? '50', 10) || 50));
			let nextMap = this.bigrams.get(prev);
			if (!nextMap) {
				nextMap = new Map();
				this.bigrams.set(prev, nextMap);
			}
			nextMap.set(next, Math.max(nextMap.get(next) ?? 0, weight));
		}
	}

	get size(): number {
		return this.entries.length;
	}

	entry(word: string): LexiconEntry | undefined {
		return this.byWord.get(word);
	}

	bigramWeight(previous: string, next: string): number {
		return this.bigrams.get(previous)?.get(next) ?? 0;
	}

	lookupRomanized(input: string): RomanMatch[] {
		const lower = input.toLowerCase();
		const queryKeys = looseKeysForQuery(lower);
		if (queryKeys.length === 0) return [];

		const candidateSet = new Set<LexiconEntry>();
		for (const qk of queryKeys) {
			for (const e of this.looseIndex.get(qk) ?? []) candidateSet.add(e);
			for (const e of this.skeletonIndex.get(skeleton(qk)) ?? []) candidateSet.add(e);
		}

		// Also include exact alias hits even if looseKey differed (e.g. "xa" -> "छ").
		for (const e of this.entries) {
			if (e.aliases.includes(lower)) {
				candidateSet.add(e);
			}
		}

		const results: RomanMatch[] = [];
		for (const entry of candidateSet) {
			const explicitAlias = entry.aliases.includes(lower);
			let quality = explicitAlias ? 1.0 : 0;
			const entryKeys = this.looseKeysByWord.get(entry.word) ?? [];
			for (const qk of queryKeys) {
				for (const k of entryKeys) {
					const q = similarity(qk, k);
					if (q > quality) quality = q;
				}
			}
			if (quality < 0.6) continue;
			const rom = this.romanization.get(entry.word) ?? '';
			const autoExact = lower === rom || (rom.endsWith('a') && lower === rom.slice(0, -1));
			results.push({ entry, quality, explicitAlias, autoExact });
		}
		return results;
	}

	romanPrefixCompletions(key: string, limit = 6): LexiconEntry[] {
		if (key.length < 3 || limit <= 0) return [];
		const matches: LexiconEntry[] = [];
		for (const entry of this.entries) {
			const keys = this.looseKeysByWord.get(entry.word) ?? [];
			if (keys.some((k) => k.length > key.length && k.startsWith(key))) {
				matches.push(entry);
				if (matches.length >= limit) break;
			}
		}
		return matches;
	}
}

let defaultLexiconInstance: NepaliLexicon | null = null;

export function getDefaultLexicon(): NepaliLexicon {
	if (!defaultLexiconInstance) {
		defaultLexiconInstance = new NepaliLexicon(RAW_ENTRIES, RAW_BIGRAMS);
	}
	return defaultLexiconInstance;
}
