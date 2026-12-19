# Akshar (अक्षर) — External Services Feasibility, Cost & Privacy Report

> **Akshar (अक्षर)** — *"Your language. Your keyboard. Your privacy."*  
> Core Product Constraint: **Free, open-source, strictly advertisement-free, zero tracking, zero project-funded backend required for normal typing.**

---

## Epistemic Status Legend

| Tag | Meaning |
| --- | --- |
| **[VERIFIED 2026]** | Verified against primary provider documentation, API terms, shutdown notices, or model cards as of 2026. |
| **[PRODUCT DECISION]** | Binding architectural or licensing decision for Akshar. |
| **[ASSUMPTION / TARGET]** | Estimated usage, latency, or future roadmap evaluation item requiring benchmark or owner approval before activation. |

---

## 1. Executive Summary & Feasibility Overview

Akshar's core typing experience (Bakaman layout, Romanized transliteration, Nepali & English predictions, spellcheck, emoji, offline Nepali cultural stickers, clipboard, and Nepali utilities) requires **zero external services and zero backend infrastructure**.

All optional expressive, speech, handwriting, and translation capabilities are evaluated below across **11 mandatory feasibility, legal, cost, privacy, and resilience criteria**.

| Service Category | Evaluated Options | Verdict | Edition Scope | Project Cost ($/mo) |
| --- | --- | --- | --- | --- |
| **1. GIF Providers** | Tenor (Discontinued), GIPHY (100 req/hr beta), KLIPY (Ad-injected), Offline Stickers + `GifProvider` abstraction | **Offline Stickers First; No Bundled GIF API** | Offline Stickers: All; `GifProvider` (BYO-key): Full opt-in | **$0** |
| **2. Voice Typing** | Android `SpeechRecognizer` (`ne-NP`), System Voice IME fallback, Future Vosk/Whisper | **Android `SpeechRecognizer` + Fallback; Evaluate Offline Later** | Full (opt-in) / Offline (external IME switch) | **$0** |
| **3. Handwriting** | Google ML Kit Digital Ink (`ne-NP`, `ne-IN`, `ne-Latn`, `ne-NP-x-gesture`) | **Viable in Full Edition Only (Opt-In Download)** | **Full Edition ONLY** (Excluded from F-Droid / Offline) | **$0** |
| **4. Translation** | IndicTrans2 Distilled-200M (`MIT`), OPUS-MT (`CC-BY-4.0`), BYO-Key Google Cloud / Self-Hosted LibreTranslate; ~~NLLB-200~~; ~~ML Kit~~ | **On-Device IndicTrans2 / OPUS-MT Primary + BYO-Key Cloud/Self-Hosted** | On-device packs: All (opt-in); Cloud: Full (BYO-key) | **$0** |
| **5. Animated Avatars** | Google MediaPipe Face Landmarker (`Apache-2.0`, 100% on-device) + Offline Reaction Stickers | **Offline Reaction Stickers First; MediaPipe Companion Activity Later** | Companion Activity Opt-In (On-Device) | **$0** |

```mermaid
flowchart LR
    subgraph Offline["Strict Offline Edition (F-Droid / Zero INTERNET)"]
        Core["Core Typing + Nepali/English NLP"]
        Stickers["Offline Nepali Cultural Stickers<br/>& Text-to-Sticker"]
        OnDevTrans["Opt-in On-Device Translation Pack<br/>(IndicTrans2 MIT / OPUS-MT CC-BY-4.0)"]
        MediaPipe["Future Companion Activity Avatar<br/>(MediaPipe Apache-2.0, On-Device)"]
        VoiceExt["External System Voice IME Switch"]
    end

    subgraph Full["Full Edition (Play Store / GitHub, Opt-In Modules)"]
        MLKit["Opt-In ML Kit Digital Ink<br/>(~20 MB On-Device ne-NP)"]
        SpeechAPI["Android SpeechRecognizer (ne-NP)<br/>(JIT Mic + Privacy Notice)"]
        BYOCloud["BYO-Key Cloud / Self-Hosted Adapters<br/>(Google Translate / LibreTranslate / GIPHY)"]
    end

    Offline -->|"Superset"| Full
```

---

## 2. Category 1: GIF Providers

### Verified 2026 Market Audit **[VERIFIED 2026]**
1. **Tenor API (Google)**: **DISCONTINUED as of June 30, 2026** (deprecated January 2026, permanently shut down June 30, 2026). **NOT VIABLE.**
2. **GIPHY API (Shutterstock)**: Self-serve Beta keys are strictly capped at **100 requests/hour** across all users sharing a key; production access requires a negotiated commercial enterprise contract. **NOT VIABLE** as a bundled free default without an explicit owner-approved commercial agreement. Viable **only** as an optional user-provided API key adapter.
3. **KLIPY API**: Emerged as a prominent post-Tenor migration API (advertises ISO 27001, SOC 2 Type II, GDPR compliance). **HOWEVER, KLIPY's core business model monetizes free/developer tiers via injected native/programmatic advertisements (`Ads API`) inside GIF search results.** Because Akshar's permanent product principle strictly forbids ads and sponsored content, **KLIPY's ad-supported tier is REJECTED** unless an explicit zero-ad, zero-tracking open-source/free tier is contractually verified and approved in writing by the project owner.

### Mandatory 11-Point Evaluation Matrix — GIF Providers

| # | Evaluation Criterion | Tenor (Google) | GIPHY (Shutterstock) | KLIPY | Akshar Recommended Path (Offline Stickers + `GifProvider` Interface) |
| --- | --- | --- | --- | --- | --- |
| **1** | **Provider** | Google Tenor API | Shutterstock GIPHY API | KLIPY Media API | Built-in Offline Nepali Stickers + Offline Text-to-Sticker + pluggable `GifProvider` (BYO-key / future owner-approved zero-ad source) |
| **2** | **Pricing** | N/A — Shut down | Beta free; Production = custom commercial contract | Free tier subsidized by Ads API; ad-free requires commercial agreement | **$0** (100% local asset packs + optional user-provided key) |
| **3** | **Free-Tier Limits** | `0` (discontinued June 30, 2026) | Strictly **100 req/hr** on Beta keys (unusable for shared app key) | High quota ONLY with ad injection | Unlimited local stickers; BYO-key bound to individual user's quota |
| **4** | **License / Terms** | Terminated | GIPHY Developer Terms; requires production approval for public apps | KLIPY ToS; monetization via Ads API conflicts with Akshar zero-ads charter | Original Akshar sticker art (`Apache-2.0` / `CC-BY-4.0`); zero vendor lock-in |
| **5** | **Attribution** | N/A | Mandatory "Powered by GIPHY" badge in search & results | Mandatory KLIPY branding + ad labels | Akshar artist credits in `NOTICE` / About screen; BYO-key displays provider badge when active |
| **6** | **Privacy Implications** | N/A | Sends user GIF search queries + IP/device headers to Shutterstock/GIPHY | Sends search queries + ad-targeting signals if Ads API enabled | **Zero network leakage** for offline stickers; BYO-key off by default, Full Edition only, explicit search box only (never reads editor buffer) |
| **7** | **Expected Usage** | None | Low (power users supplying personal key only) | None (**Rejected**) | High everyday usage for Dashain, Tihar, New Year, tea/momo, everyday Nepali reaction stickers |
| **8** | **Potential Abuse** | N/A | Embedded app key extraction & quota exhaustion (avoided by not bundling key) | Unwanted sponsored/ad GIF injection into user keyboard | Malicious third-party `.flex` sticker pack ZIPs -> mitigated via hardened `ZipUtils` (see [THREAT_MODEL.md](THREAT_MODEL.md)) |
| **9** | **Rate Limiting** | N/A | Client-side 400 ms search debounce + 10-min local LRU cache + backoff on `429` | N/A | Local stickers: none needed. Optional `GifProvider`: strict debounce (≥400 ms), local response cache, circuit breaker on HTTP `429` |
| **10** | **Failure Behavior** | Permanently unavailable | Clear inline notice ("Rate limit / offline") + instant fallback to Offline Stickers & Emoji | N/A | Offline Stickers & Text-to-Sticker work 100% offline with zero degradation |
| **11** | **Replacement Strategy** | Already replaced | `GifProvider` Kotlin interface allows instant swap without touching IME UI | Rejected; can only be reconsidered if zero-ad contract approved by owner | Pluggable `GifProvider` interface supports future self-hosted community FOSS media index or owner-approved zero-ad provider |

> [!IMPORTANT]
> **[PRODUCT DECISION — GIFs]**: Prioritize **100% offline original Nepali cultural sticker packs + an offline Nepali Text-to-Sticker generator** first. Implement `GifProvider` cleanly behind a feature flag (off by default, Full Edition only), and do **not** embed any commercial/ad-funded GIF API key without explicit project-owner approval.

---

## 3. Category 2: Voice Typing (`ne-NP`)

### Verified 2026 Technical Reality **[VERIFIED 2026]**
- Android's built-in `android.speech.SpeechRecognizer` delegates to the user's installed system speech recognition service (typically Google Speech Services).
- **Online Nepali (`ne-NP`)** recognition performs reliably via Google Speech Services.
- **Offline Nepali (`ne-NP`) Caveat**: Google does **NOT** guarantee downloadable offline `ne-NP` speech packs on Android; passing `RecognizerIntent.EXTRA_PREFER_OFFLINE = true` for `ne-NP` routinely fails with `ERROR_NETWORK` or `ERROR_CLIENT` on standard consumer Android builds.
- **Future Offline Open-Source Path**: Quantized on-device **Vosk** (`Apache-2.0`) or **Whisper** (`MIT`) models could enable true offline Nepali dictation, but require formal Word Error Rate (WER), RAM, and latency benchmarking on Nepali speech before shipping.

### Mandatory 11-Point Evaluation Matrix — Voice Typing

| # | Evaluation Criterion | Android `SpeechRecognizer` (`ne-NP`) — Primary (Full Edition Opt-In) | System Voice IME Switch (`switchToVoiceInputMethod()`) — Fallback / Offline | Future On-Device Vosk / Quantized Whisper (Optional Download) |
| --- | --- | --- | --- | --- |
| **1** | **Provider** | Device-installed Android `SpeechRecognizer` (commonly Google Speech Services) | Installed external Android Voice IME (e.g., Google Voice Typing, FUTO Voice, Sayboard) | Local open-source ASR runtime (Vosk / Whisper.cpp / ONNX) |
| **2** | **Pricing** | **$0** to Akshar project | **$0** to Akshar project | **$0** (optional static model file hosted on GitHub Releases / mirror) |
| **3** | **Free-Tier Limits** | Governed by OS/device speech service (no developer API quota) | None | Unlimited (runs locally on CPU/NPU) |
| **4** | **License / Terms** | Android SDK public API (`Apache-2.0`); underlying service subject to user's OS/Google ToS | Standard Android `InputMethodManager` API | Vosk (`Apache-2.0`), Whisper (`MIT`); verify Nepali fine-tuned checkpoint license separately |
| **5** | **Attribution** | Standard OS speech provider disclosure in UI/settings | None required | Include runtime & model license in `NOTICE` and AboutLibraries |
| **6** | **Privacy Implications** | **Audio is transmitted to the device's configured SpeechRecognizer provider** (e.g., Google) when online; MUST display explicit one-time privacy consent before first use and request `RECORD_AUDIO` JIT only | Audio handled entirely by user's chosen external Voice IME; Akshar never requests `RECORD_AUDIO` | **100% private on-device**; zero audio leaves device |
| **7** | **Expected Usage** | Moderate–High for long Nepali messages where dictation is faster than Bakaman/Romanized | Universal fallback in Strict Offline Edition or when `SpeechRecognizer` unavailable | High among privacy-first users once Nepali WER is validated **[ASSUMPTION / TARGET]** |
| **8** | **Potential Abuse** | Accidental hot-mic / background capture -> mitigated via visible recording indicator, immediate stop on IME hide/blur/screen-off, disabled in password fields | N/A | Storage/battery drain from repeated model downloads -> mitigated via Wi-Fi prompt, SHA-256 check, explicit delete control |
| **9** | **Rate Limiting** | Silence auto-stop (e.g., 5–8 s), max single-utterance cap (60 s), exponential backoff after repeated `ERROR_RECOGNIZER_BUSY` | N/A | Max utterance buffer cap to bound RAM on 3–4 GB devices |
| **10** | **Failure Behavior** | On `ERROR_NETWORK`, `ERROR_NO_MATCH`, or missing recognizer -> show clear Nepali/English toast and offer one-tap fallback to `switchToVoiceInputMethod()` or return to keyboard | If no voice IME installed -> show brief guidance message cleanly | Fall back cleanly to keyboard or system speech recognizer |
| **11** | **Replacement Strategy** | Behind clean `VoiceInputProvider` interface; swappable with on-device Whisper/Vosk without changing keyboard UI | Always retained as zero-permission fallback | Model weights versioned & independently replaceable via checksummed packs |

---

## 4. Category 3: Handwriting Recognition (Devanagari / Nepali)

### Verified 2026 Technical Reality **[VERIFIED 2026]**
- **Google ML Kit Digital Ink Recognition** officially provides native recognition models for **`ne-NP`**, **`ne-IN`**, **`ne-Latn`**, and **`ne-NP-x-gesture`**.
- Recognition executes **100% offline on-device** once the user downloads the ~20 MB language model.
- **License & F-Droid Constraint**: Google ML Kit SDK is **proprietary** (Google ML Kit Terms of Service prohibit reverse engineering and include lightweight API usage/diagnostic telemetry to Google Play Services/ML Kit infrastructure). Therefore, **ML Kit is strictly incompatible with F-Droid and Akshar's Strict Offline Edition**.

### Mandatory 11-Point Evaluation Matrix — Handwriting Recognition

| # | Evaluation Criterion | Google ML Kit Digital Ink Recognition (`ne-NP`, `ne-IN`, `ne-Latn`, `ne-NP-x-gesture`) | Future Open-Source Devanagari Stroke Model (ONNX / LiteRT) |
| --- | --- | --- | --- |
| **1** | **Provider** | Google ML Kit (`com.google.mlkit:digital-ink-recognition`) | Open-source custom/academic Devanagari online-handwriting CNN/RNN |
| **2** | **Pricing** | **$0** (free SDK and model downloads) | **$0** (self-hosted release artifact) |
| **3** | **Free-Tier Limits** | Unlimited on-device inference; model downloads served via Google infrastructure | Unlimited |
| **4** | **License / Terms** | **Proprietary Google ML Kit Terms of Service** (no reverse engineering; incompatible with F-Droid FOSS rules) | Must be `Apache-2.0` / `MIT` code + permissively licensed training corpus |
| **5** | **Attribution** | Google ML Kit license/terms notice surfaced in Full Edition About & opt-in dialog | Dataset & model authors credited in `NOTICE` & `ASSET_PROVENANCE` |
| **6** | **Privacy Implications** | Stroke coordinates processed **100% on-device**; however, ML Kit SDK transmits basic API diagnostic/install metrics to Google -> **MUST isolate strictly to Full Edition, disabled by default, downloaded ONLY after explicit user opt-in with disclosure** | **Zero telemetry**, 100% offline, F-Droid eligible |
| **7** | **Expected Usage** | Niche–Moderate (elderly users, learners drawing Devanagari conjuncts, stylus/tablet users) **[ASSUMPTION / TARGET]** | Same, expanding availability to F-Droid / Offline Edition users |
| **8** | **Potential Abuse** | Unintended mobile-data usage from automatic model downloads -> mitigated by explicit opt-in download button + Wi-Fi confirmation (~20 MB) | Corrupted downloaded weights -> mitigated via mandatory SHA-256 verification |
| **9** | **Rate Limiting** | Stroke recognition debounced (150–250 ms after pen-up); single-threaded background dispatcher to prevent UI jank | Same stroke debounce + bounded inference time (<50 ms target) |
| **10** | **Failure Behavior** | Model not downloaded -> show opt-in download card (Full Edition); in Offline Edition -> handwriting panel omitted or displays clear FOSS notice; recognition error -> keep raw canvas & allow clear/retry | Fallback to Bakaman / Romanized keyboard seamlessly |
| **11** | **Replacement Strategy** | Encapsulated behind `HandwritingProvider` interface (`:feature:handwriting-mlkit` in `full` flavor only); zero coupling with core IME | Drop-in `HandwritingProvider` implementation replacing ML Kit for both editions once Nepali accuracy reaches parity |

---

## 5. Category 4: Translation (Nepali ↔ English / Hindi)

### Verified 2026 Technical & Licensing Audit **[VERIFIED 2026]**
- **Preferred Privacy-First On-Device Open-Source Models**:
  - **IndicTrans2 Distilled-200M (AI4Bharat)**: **MIT License** (both code and weights), natively supports Nepali (`npi_Deva`) ↔ English (`eng_Latn`) & Hindi (`hin_Deva`); convertible to INT8/INT4 quantized ONNX / ExecuTorch as an opt-in downloadable pack.
  - **OPUS-MT (Helsinki-NLP)**: **CC-BY-4.0** lightweight MarianMT bilingual models (`ne-en` / `en-ne` or Indic clusters) suitable as a smaller footprint alternative.
- **Explicitly EXCLUDED Options**:
  - **Meta NLLB-200**: **EXCLUDED** — model weights are licensed under **CC BY-NC 4.0** (Non-Commercial), which is incompatible with Apache-2.0 open-source redistribution and app-store policies.
  - **Google ML Kit On-Device Translation**: **EXCLUDED** — does **not** ship an offline Nepali (`ne`) translation model.
  - **Unauthorized Google Translate Web Scraping Endpoints**: **STRICTLY FORBIDDEN** (ToS violation, fragile, unethical).
- **Cloud / Self-Hosted Provider Abstraction (Full Edition Opt-In, User-Supplied Credentials)**:
  - **Google Cloud Translation API (v2/v3)**: Supports `ne`, `en`, `hi`; **$20 per million characters** after **500,000 free characters/month** per Google Cloud billing account. **$0 cost to Akshar** when users supply their own personal API key.
  - **Self-Hosted LibreTranslate (`AGPLv3` server) / Argos Translate (`MIT` engine)**: Users can point Akshar to their own self-hosted HTTPS endpoint (or LAN instance) with zero third-party cloud dependency.

### Mandatory 11-Point Evaluation Matrix — Translation

| # | Evaluation Criterion | On-Device IndicTrans2 Distilled-200M (`MIT`) / OPUS-MT (`CC-BY-4.0`) — **Primary** | BYO-Key Google Cloud Translation API (Full Edition Opt-In) | Self-Hosted LibreTranslate / Argos Translate (Full Edition Opt-In) |
| --- | --- | --- | --- | --- |
| **1** | **Provider** | AI4Bharat (IndicTrans2) / Helsinki-NLP (OPUS-MT) via local ONNX/ExecuTorch runtime | Google Cloud Translation API (user's own GCP project/key) | User's own LibreTranslate (`AGPLv3` HTTP API) or on-device Argos (`MIT`) |
| **2** | **Pricing** | **$0** (opt-in static quantized model download) | **$0** to Akshar; user pays Google ($0 for first 500k chars/mo, then $20/M chars) | **$0** to Akshar (user hosts server or runs locally) |
| **3** | **Free-Tier Limits** | Unlimited offline inference | 500,000 characters/month free per user GCP account | Unlimited (bounded by user's hardware) |
| **4** | **License / Terms** | IndicTrans2: **`MIT`**; OPUS-MT: **`CC-BY-4.0`** (both commercial & FOSS-compatible) | Google Cloud Platform Terms of Service (governed by user's key) | Client calls HTTP REST API (no AGPL linking in Akshar); Argos Translate is `MIT` |
| **5** | **Attribution** | Credit AI4Bharat / Helsinki-NLP in `NOTICE`, AboutLibraries, and model download card | Display "Translated via Google Cloud Translation" indicator when active | Display configured endpoint label |
| **6** | **Privacy Implications** | **100% private on-device**; zero text leaves device; usable in Offline Edition (via manual/opt-in pack import) | **Explicitly selected/entered translation box text ONLY** sent over HTTPS to Google; **NEVER** sends surrounding editor text; disabled in password/incognito fields | Explicit translation box text only sent to user-controlled server; TLS enforced by default |
| **7** | **Expected Usage** | Moderate–High (bilingual Nepali ↔ English messaging, learning, drafting) **[ASSUMPTION / TARGET]** | Low–Moderate (power users needing highest accuracy or extra languages) | Low (self-hosting / privacy enthusiasts) |
| **8** | **Potential Abuse** | Storage bloat / low-RAM OOM on budget devices -> mitigated via opt-in download, quantized model size cap, lazy load & idle unload (60 s) | Accidental billing spikes on user's GCP key -> mitigated via explicit "Translate" button (no per-keystroke live calls), character counter, and configurable daily local cap | SSRF / malicious URL entry -> validate `https://` scheme (optional explicit LAN opt-in), disallow `file://` |
| **9** | **Rate Limiting** | Max input length (500–1,000 chars per request), cancellable coroutine job | Explicit trigger (no auto-fire on every keystroke), local client token bucket + HTTP `429` exponential backoff | Same explicit trigger + timeout (10 s) + retry cap |
| **10** | **Failure Behavior** | Model missing -> prompt opt-in download; OOM/error -> unload session gracefully and keep user's original text intact | Network error / invalid key / quota exceeded -> inline error banner preserving original text; never crashes IME | Timeout / unreachable -> inline error preserving original text |
| **11** | **Replacement Strategy** | `TranslationProvider` Kotlin interface decouples UI from runtime; swap quantized models cleanly as smaller Nepali models emerge | Same `TranslationProvider` interface; never embeds a project-funded key without explicit owner sign-off | Same `TranslationProvider` interface |

> [!CAUTION]
> **Hard Policy**: Akshar MUST NEVER integrate unauthorized Google Translate web-scraping endpoints, MUST NEVER bundle `CC BY-NC` weights (such as Meta NLLB-200), and MUST NEVER activate a project-funded paid cloud translation backend without explicit project-owner approval.

---

## 6. Category 5: Animated Avatars & Face Tracking

### Verified 2026 Technical Reality **[VERIFIED 2026]**
- **Google MediaPipe Face Landmarker**: Both the **MediaPipe Tasks Vision SDK** and the **`face_landmarker.task` model weights** are licensed under **Apache License 2.0**, executing **100% on-device** with zero cloud dependency.
- **Privacy & UX Scoping**: Camera access inside an `InputMethodService` is intrusive, battery-heavy, and raises legitimate user distrust. Therefore, Akshar will ship **simple 100% offline animated reaction stickers first** (zero camera needed) and confine any future MediaPipe face-tracking avatar creator strictly to a **visible companion Activity** launched only upon explicit user tap.

### Mandatory 11-Point Evaluation Matrix — Animated Avatars / Face Tracking

| # | Evaluation Criterion | Offline Animated Reaction Stickers (Phase 5 — Ship First) | Google MediaPipe Face Landmarker (Future Companion Activity Opt-In) |
| --- | --- | --- | --- |
| **1** | **Provider** | Original Akshar vector/animated WebP/GIF sticker packs (bundled/local) | Google MediaPipe Tasks Vision (`face_landmarker.task`) |
| **2** | **Pricing** | **$0** | **$0** |
| **3** | **Free-Tier Limits** | Unlimited | Unlimited (100% local inference) |
| **4** | **License / Terms** | `Apache-2.0` / `CC-BY-4.0` original assets | **`Apache-2.0`** (both SDK and `face_landmarker.task` weights) |
| **5** | **Attribution** | Akshar contributor credits in `NOTICE` | Google MediaPipe Apache-2.0 notice in `NOTICE` & AboutLibraries |
| **6** | **Privacy Implications** | **Zero camera, zero network, zero telemetry** | **100% on-device**; `CAMERA` permission requested JIT inside companion Activity ONLY during visible interaction; **never** runs in `InputMethodService` or background; zero raw camera frames saved or uploaded |
| **7** | **Expected Usage** | Moderate–High (expressive messaging in WhatsApp/Messenger/Viber) | Low–Moderate (opt-in custom avatar creation) **[ASSUMPTION / TARGET]** |
| **8** | **Potential Abuse** | Oversized animated sticker files slowing keyboard panel -> enforce max dimensions (512×512) & file size (<300 KB/sticker) | Thermal throttling / battery drain from continuous face tracking -> cap preview FPS (15–30 FPS), auto-stop camera immediately on `onPause()` / 60 s idle |
| **9** | **Rate Limiting** | Local Coil decode cache cap | Frame dropping (process latest frame only, drop queued frames) |
| **10** | **Failure Behavior** | Fallback to static PNG preview if host app rejects animated MIME type via `commitContent()` | Permission denied or low-end GPU unsupported -> stay in static avatar/sticker picker cleanly without error loop |
| **11** | **Replacement Strategy** | Standard `.flex` sticker pack schema | Behind `AvatarCaptureEngine` interface in optional companion feature module; completely removable without impacting keyboard |

---

## 7. Summary Decision Gate & Owner Sign-Off Checklist **[PRODUCT DECISION]**

Before activating ANY external or downloadable service in a release build, the following invariants MUST hold:

1. **Zero Paid Production Services Activated**: No paid API keys, cloud servers, or metered commercial contracts are active in Akshar (`$0/month` recurring project infrastructure cost).
2. **Zero Project-Owned Backend Required for Normal Typing**: Even if `github.com/Rajsitaula/akshar` goes offline permanently, every installed Akshar keyboard continues typing Nepali (Bakaman + Romanized), English, suggestions, emoji, offline stickers, and Nepali utilities with zero disruption.
3. **Zero Ad-Funded APIs**: KLIPY's ad-supported tier and any other ad-injecting media API remain permanently blocked unless an explicit zero-ad, zero-tracking agreement is verified and approved by the project owner.
4. **Strict Offline Edition Purity**: `offline` flavor builds contain **zero** `INTERNET` permission and **zero** proprietary Google ML Kit binaries, guaranteeing F-Droid eligibility.
5. **Owner Approval Gate**: Any future proposal to (a) fund a commercial API key (e.g., GIPHY Enterprise, Google Cloud Translation), (b) run a project-hosted media/translation relay, or (c) accept a non-Apache-2.0/MIT dependency MUST receive explicit written sign-off from the project owner.
