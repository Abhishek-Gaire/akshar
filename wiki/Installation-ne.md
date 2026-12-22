🌐 **Language:** [English](Installation) | **नेपाली**

> [!NOTE]
> **अनुवाद स्थिति (Translation Status):** यो नेपाली पृष्ठ प्रारम्भिक सामुदायिक मस्यौदा हो र नेपाली भाषी समीक्षकहरूद्वारा समीक्षाधीन छ। प्राविधिक शब्द, कमाण्ड र फाइल पथहरू अङ्ग्रेजी मूल संस्करणअनुसार यथावत् राखिएका छन्। सुधारका लागि [भाषा योगदान](Linguistic-Contributions-ne) हेर्नुहोस्।

# अक्षर (Akshar) इन्स्टलेसन गाइड

अक्षर किबोर्ड **गुगल प्ले क्लोज्ड टेस्टिङ** (Strict Offline संस्करण) तथा सिधै GitHub Releases बाट **स्थायी रूपमा हस्ताक्षरित Android Alpha APK** का रूपमा वितरण गरिन्छ (GitHub APK का लागि कुनै खाता वा लगइन आवश्यक पर्दैन)।

> [!NOTE]
> **Alpha सफ्टवेयर सूचना:** अक्षर अझै सक्रिय प्रारम्भिक विकास चरणमा छ र **production-ready छैन**। `v0.7.0-alpha.1` देखि आधिकारिक प्याकेज ID `org.projectakshar.keyboard` प्रयोग गरिएको छ, जसले Gboard, Hamro Keyboard र FlorisBoard सँगै बिना कुनै अवरोध इन्स्टल हुन्छ।

---

## प्रणाली आवश्यकताहरू (System Requirements)

| प्लेटफर्म | आवश्यकता / स्थिति |
| :--- | :--- |
| **Android** | Android 8.0 Oreo वा सोभन्दा नयाँ (`minSdk = 26`, `targetSdk = 36`) |
| **प्याकेज ID (आधिकारिक रिलीज र Google Play)** | `org.projectakshar.keyboard` *(Gboard र FlorisBoard सँगै चल्ने)* |
| **प्याकेज ID (स्थानीय Debug बिल्ड)** | `org.projectakshar.keyboard.debug` |
| **Google Play** | **क्लोज्ड टेस्टिङ सक्रिय (Active)** - Strict Offline संस्करण (`org.projectakshar.keyboard`) |
| **F-Droid (स्वतन्त्र रिपो र आधिकारिक तयारी)** | **अक्षर आधिकारिक F-Droid रिपोजिटरी** (`https://rajsitaula.github.io/akshar/fdroid/repo`, QR र गाइड: `projectakshar.org/download#fdroid`); **आधिकारिक F-Droid.org** शुद्ध FOSS रेसिपी तयार (स्वीकृति बाँकी) - हेर्नुहोस् [`docs/FDROID.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/FDROID.md) |
| **iOS** | **प्रारम्भिक प्रोटोटाइप (Early prototype)** - App Store वा TestFlight मा अझै उपलब्ध छैन; डेभलपरहरूले Xcode मा सोर्सबाट एप र किबोर्ड बनाउन सक्छन् ([iOS Development](iOS-Development)) |

---

## विकल्प १: अक्षरको बेटा परीक्षणमा सहभागी हुने तरिका (Google Play Closed Testing)

गुगल प्ले स्टोरमा अक्षरको **Strict Offline संस्करण** (`org.projectakshar.keyboard`, शून्य `INTERNET` र शून्य `RECORD_AUDIO`) उपलब्ध छ:

१. सबैभन्दा पहिले तलको फाराम भर्नुहोस्।  
https://forms.gle/YvtEwjhJ9dVjb53t5

२. फाराम भरिसकेपछि केही समय पर्खनुहोस्। तपाईंको इमेल ठेगाना परीक्षकहरूको सूचीमा थपिनेछ।

३. सूचीमा इमेल थपिएपछि तलको लिङ्कमा गएर परीक्षणमा सहभागी हुनुहोस् (Join Testing)।  
https://play.google.com/apps/testing/org.projectakshar.keyboard

४. त्यसपछि गुगल प्ले स्टोरबाट अक्षर किबोर्ड डाउनलोड गर्नुहोस्।  
https://play.google.com/store/apps/details?id=org.projectakshar.keyboard *(नोट: चरण १-३ पूरा हुनुअघि यो लिङ्क "Not Found" देखिनु सामान्य हो।)*

> [!IMPORTANT]
> **नोट:** फाराम भर्दा र गुगल प्ले स्टोरमा एउटै गुगल खाता प्रयोग गर्नुहोला। गुगल प्ले परीक्षण पूर्णतः ऐच्छिक हो - खाता बिना प्रयोग गर्न तलको प्रत्यक्ष GitHub APK डाउनलोड गर्न सक्नुहुन्छ। किबोर्ड प्रयोग गर्नुहोस्, त्रुटिहरू औँल्याउनुहोस् र आफ्ना अमूल्य सुझावहरू दिनुहोस्। **हाम्रो भाषा, हाम्रो अक्षर। 🇳🇵**

---

## कुन संस्करण छान्ने? Strict Offline बनाम Full

अक्षर एउटै खुला-स्रोत कोडबेसबाट दुई Android संस्करणमा तयार हुन्छ ([ADR-0004](https://github.com/Rajsitaula/akshar/blob/main/docs/adr/0004-distribution-variants-offline-vs-full.md)):

| तुलना | Strict Offline संस्करण (`offline`) *(सिफारिस गरिएको)* | Full संस्करण (`full`) |
| :--- | :--- | :--- |
| **`INTERNET` अनुमति** | **छैन (ABSENT)** *(CI द्वारा प्रमाणित)* | **हाल छैन** *(भविष्यका ऐच्छिक जडित सुविधाका लागि मात्र सुरक्षित)* |
| **`RECORD_AUDIO` अनुमति** | **छैन (ABSENT)** *(CI द्वारा प्रमाणित)* | **घोषित** *(केवल Voice Typing का लागि ऐच्छिक अनुमति)* |
| **नेपाली र अङ्ग्रेजी मूल टाइपिङ** | १००% अफलाइन | १००% अफलाइन |
| **बकमान, रोमनाइज्ड, वर्णमाला, QWERTY** | समावेश | समावेश |
| **शब्दकोश, सुझाव र व्यक्तिगत शब्दकोश** | समावेश (१००% अफलाइन) | समावेश (१००% अफलाइन) |
| **हस्तलेखन, टेक्स्ट एडिटिङ, विक्रम संवत्, प्रीति उपकरण** | समावेश (१००% अफलाइन) | समावेश (१००% अफलाइन) |
| **इन-किबोर्ड भ्वाइस टाइपिङ (`ne-NP` / `en-US`)** | छैन *(अफलाइन सूचना र सिस्टम भ्वाइस विकल्प देखाइन्छ)* | समावेश *(ट्याप गरेपछि मात्र; पासवर्ड फिल्डमा बन्द)* |
| **विज्ञापन, ट्र्याकिङ र खाता** | **शून्य** | **शून्य** |

---

## प्रमाणित रिलिज र सिधा डाउनलोड लिंकहरू

<!-- AKSHAR:GENERATED:START id="installation-releases-ne" -->
- **न्यूनतम आवश्यकता:** Android 8.0+ (API `26`+), वर्तमान स्रोत संस्करण `0.8.0-alpha.1` (प्रारम्भिक अल्फा - अझै उत्पादन-तयार होइन)।
- **आधिकारिक रिलिज पृष्ठ:** [GitHub Releases](https://github.com/Rajsitaula/akshar/releases) (रिलिज नोट्स: [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md))।

| ट्याग | च्यानल | रिलिज नोट्स |
| :--- | :--- | :--- |
| `v0.8.0-alpha.1` | अल्फा प्रि-रिलिज | [`v0.8.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.8.0-alpha.1.md) |
| `v0.7.1-alpha.1` | अल्फा प्रि-रिलिज | [`v0.7.1-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.7.1-alpha.1.md) |
| `v0.7.0-alpha.1` | अल्फा प्रि-रिलिज | [`v0.7.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.7.0-alpha.1.md) |
| `v0.6.0-alpha.1` | अल्फा प्रि-रिलिज | [`v0.6.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.6.0-alpha.1.md) |
| `v0.5.0-alpha.1` | अल्फा प्रि-रिलिज | [`v0.5.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.5.0-alpha.1.md) |
| `v0.4.0-alpha.1` | अल्फा प्रि-रिलिज | [`v0.4.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.4.0-alpha.1.md) |
| `v0.3.0-alpha.1` | अल्फा प्रि-रिलिज | [`v0.3.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.3.0-alpha.1.md) |
| `v0.2.0-alpha.1` | अल्फा प्रि-रिलिज | [`v0.2.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.2.0-alpha.1.md) |
| `v0.1.0-alpha.1` | अल्फा प्रि-रिलिज | [`v0.1.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.1.0-alpha.1.md) |

*प्रमाणित APK र `SHA256SUMS.txt` सधैं आधिकारिक [GitHub Releases](https://github.com/Rajsitaula/akshar/releases) पृष्ठबाट मात्र डाउनलोड गर्नुहोस्।*
<!-- AKSHAR:GENERATED:END id="installation-releases-ne" -->

---

## Android फोनमा APK इन्स्टल गर्ने विधि

### तरिका १: सिधै फोनबाट इन्स्टल गर्नुहोस्
1. माथिको तालिकाबाट **Strict Offline** वा **Full** `.apk` फाइल डाउनलोड गर्नुहोस्।
2. ब्राउजरको Downloads वा File Manager बाट डाउनलोड भएको `.apk` खोल्नुहोस्।
3. Android ले **Install unknown apps** अनुमति मागेमा उक्त ब्राउजर वा File Manager का लागि अनुमति दिनुहोस् (इन्स्टलपछि पुनः बन्द गर्न सकिन्छ)।
4. **Install** मा ट्याप गर्नुहोस्।
5. **Akshar (अक्षर)** एप खोलेर **[सुरुवात गाइड](Getting-Started-ne)** अनुसार सेटअप पूरा गर्नुहोस्।

### तरिका २: कम्प्युटरबाट `adb` प्रयोग गरेर
```bash
adb install -r akshar-v0.8.0-alpha.1-offline-release.apk
```

---

## APK फाइलको शुद्धता (`SHA256SUMS.txt`) जाँच्नुहोस्

इन्स्टल गर्नुअघि डाउनलोड भएको APK आधिकारिक GitHub Release सँग मिल्छ कि मिल्दैन भनेर जाँच्न सकिन्छ:

### Linux वा macOS मा
```bash
sha256sum -c --ignore-missing SHA256SUMS.txt
# macOS विकल्प:
shasum -a 256 -c --ignore-missing SHA256SUMS.txt
```

### Windows (PowerShell) मा
```powershell
Get-FileHash .\akshar-v0.8.0-alpha.1-offline-release.apk -Algorithm SHA256
Get-Content .\SHA256SUMS.txt
```
दुवै SHA-256 मान अक्षरशः मिल्नुपर्छ।

---

## अपडेट गर्ने वा संस्करण फेर्ने तरिका

- **एउटै रिलिज शृङ्खलामा अपडेट (`v0.7.0-alpha.1`+):** GitHub Release APK, Obtainium र अक्षरको आफ्नै F-Droid रिपोजिटरीले एउटै स्थायी हस्ताक्षर कुञ्जी (`org.projectakshar.keyboard`) प्रयोग गर्ने भएकाले सिधै माथिबाट अपडेट गर्न सकिन्छ। Google Play र GitHub/F-Droid बीच बदल्नुपरेमा पहिले ब्याकअप गरी पुरानो एप अनइन्स्टल गरेर नयाँ इन्स्टल गर्नुहोस् ([`docs/FDROID.md`](https://github.com/Rajsitaula/akshar/blob/main/docs/FDROID.md))।
- **Full बाट Strict Offline मा जान:** अनुमतिहरू सफा रूपमा रिसेट गर्न पहिले पुरानो `org.projectakshar.keyboard` अनइन्स्टल गरी Strict Offline APK इन्स्टल गर्नुहोस्।
- **स्रोत कोडबाट आफैँ बिल्ड गर्न:** **[Build From Source](Build-From-Source)** हेर्नुहोस्।

---

## अर्को चरण

- किबोर्ड सक्रिय गरी प्रयोग सुरु गर्नुहोस्: **[सुरुवात गाइड](Getting-Started-ne)**
- गोपनीयता र अनुमतिहरू बुझ्नुहोस्: **[अफलाइन र गोपनीयता](Offline-Privacy-ne)**
- समस्या आएमा: **[Troubleshooting](Troubleshooting)**
