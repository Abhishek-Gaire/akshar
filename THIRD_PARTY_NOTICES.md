# Third-Party Notices

This document records verified third-party software libraries, native crates, and bundled assets present in **Akshar (अक्षर)** as of the Phase 0 baseline (derived from FlorisBoard commit `2a44855c7fcce943a2d3b2092fe45808037ad258`).

An interactive view of Android dependency licenses is also built into the companion application under **Settings → About → Third-party licenses** (powered by AboutLibraries).

For full licensing policy, SBOM generation plans, and dataset/model licensing rules, see [docs/LICENSING.md](docs/LICENSING.md) and [docs/DATA_SOURCES.md](docs/DATA_SOURCES.md).

---

## 1. Upstream Foundation

| Component | Source | Copyright | License | Notes |
| --- | --- | --- | --- | --- |
| **FlorisBoard** (`2a44855c`) | https://github.com/florisboard/florisboard | Copyright 2020–2026 The FlorisBoard Contributors | Apache-2.0 | Primary upstream Android IME foundation; full Git history and copyright headers preserved |

---

## 2. Direct Android & Kotlin Dependencies (`gradle/libs.versions.toml`)

All versions below are verified against the active `2a44855c` baseline (`gradle/libs.versions.toml`). Zero `-SNAPSHOT` dependencies are present.

| Component | Artifact (`group:artifact`) | Version | License | Verification |
| --- | --- | --- | --- | --- |
| **AndroidX Activity** | `androidx.activity:activity-{compose,ktx}` | `1.13.0` | Apache-2.0 | Verified (AOSP/AndroidX) |
| **AndroidX Autofill** | `androidx.autofill:autofill` | `1.3.0` | Apache-2.0 | Verified (AOSP/AndroidX) |
| **AndroidX Collection** | `androidx.collection:collection-ktx` | `1.6.0` | Apache-2.0 | Verified (AOSP/AndroidX) |
| **AndroidX Compose BOM & UI** | `androidx.compose:compose-bom`, `ui`, `material3`, `material-icons-extended`, `runtime-livedata` | `2026.03.01` | Apache-2.0 | Verified (AOSP/AndroidX) |
| **AndroidX Core KTX** | `androidx.core:core-ktx` | `1.18.0` | Apache-2.0 | Verified (AOSP/AndroidX) |
| **AndroidX Core Splashscreen** | `androidx.core:core-splashscreen` | `1.2.0` | Apache-2.0 | Verified (AOSP/AndroidX) |
| **AndroidX Emoji2** | `androidx.emoji2:emoji2`, `emoji2-views` | `1.6.0` | Apache-2.0 | Verified (AOSP/AndroidX) |
| **AndroidX ExifInterface** | `androidx.exifinterface:exifinterface` | `1.4.2` | Apache-2.0 | Verified (AOSP/AndroidX) |
| **AndroidX Navigation Compose** | `androidx.navigation:navigation-compose` | `2.9.7` | Apache-2.0 | Verified (AOSP/AndroidX) |
| **AndroidX ProfileInstaller** | `androidx.profileinstaller:profileinstaller` | `1.4.1` | Apache-2.0 | Verified (AOSP/AndroidX) |
| **AndroidX Room** | `androidx.room:room-{runtime,compiler}` | `2.8.4` | Apache-2.0 | Verified (AOSP/AndroidX) |
| **AndroidX Window Core** | `androidx.window:window-core` | `1.5.1` | Apache-2.0 | Verified (AOSP/AndroidX) |
| **Cache4k** | `io.github.reactivecircus.cache4k:cache4k` | `0.14.0` | Apache-2.0 | Verified via `ReactiveCircus/cache4k` |
| **Coil 3** | `io.coil-kt.coil3:coil-{compose,gif}` | `3.4.0` | Apache-2.0 | Verified via `coil-kt/coil` (no `coil-network-*` module) |
| **Kotlin & Reflection** | `org.jetbrains.kotlin:kotlin-reflect` | `2.3.20` | Apache-2.0 | Verified (JetBrains) |
| **KotlinX Coroutines** | `org.jetbrains.kotlinx:kotlinx-coroutines-android` | `1.10.2` | Apache-2.0 | Verified (JetBrains) |
| **KotlinX Serialization** | `org.jetbrains.kotlinx:kotlinx-serialization-json` | `1.11.0` | Apache-2.0 | Verified (JetBrains) |
| **MaterialKolor** | `com.materialkolor:material-kolor-android` | `4.1.1` | **MIT** | Verified via `jordond/MaterialKolor` |
| **AboutLibraries** | `com.mikepenz:aboutlibraries-{core,compose-m3}` | `14.0.1` | Apache-2.0 | Verified via `mikepenz/AboutLibraries` |
| **Compose Tooltip** | `dev.patrickgold.compose.tooltip:tooltip` | `0.2.0-rc02` | Apache-2.0 | Verified via `patrickgold/compose-tooltip` |
| **JetPref** | `dev.patrickgold.jetpref:jetpref-{datastore-model,datastore-model-processor,datastore-ui,material-ui}` | `0.3.0` | Apache-2.0 | Verified directly from `patrickgold/jetpref` `LICENSE` |

### Testing & Build-Only Dependencies

| Component | Artifact | Version | License | Verification |
| --- | --- | --- | --- | --- |
| **Android Gradle Plugin** | `com.android.{application,library,test}` | `9.0.0` | Apache-2.0 | Verified (Google/AOSP) |
| **KSP** | `com.google.devtools.ksp` | `2.3.5` | Apache-2.0 | Verified (Google) |
| **KotlinX Kover** | `org.jetbrains.kotlinx.kover` | `0.9.8` | Apache-2.0 | Verified (JetBrains) |
| **Kotest** | `io.kotest:kotest-{assertions-core,property,runner-junit5}` | `6.1.11` | Apache-2.0 | Verified via `kotest/kotest` |
| **Turbine** | `app.cash.turbine:turbine` | `1.2.1` | Apache-2.0 | Verified via `cashapp/turbine` |
| **AndroidX Test & Benchmark** | `androidx.test.ext:junit`, `espresso-core`, `uiautomator`, `benchmark-macro-junit4` | `1.3.0` / `3.7.0` / `2.3.0` / `1.4.1` | Apache-2.0 | Verified (AOSP/AndroidX) |

---

## 3. Native / Rust Dependencies (`:lib:native`)

The upstream `:lib:native` module builds `libfl_native.so` via Cargo (`lib/native/src/main/rust/Cargo.toml` and `Cargo.lock`). Because Android's AboutLibraries plugin does not scan Cargo crates automatically, Rust dependencies are tracked explicitly here and in `app/src/main/config/libraries/`.

| Crate | Version | Source | License | Notes |
| --- | --- | --- | --- | --- |
| **`jni`** | `0.21.1` | https://github.com/jni-rs/jni-rs | Apache-2.0 OR MIT | Direct dependency for JNI bridge |
| **Transitive Cargo crates** (`Cargo.lock`) | Locked | crates.io | Permissive (MIT / Apache-2.0 / Unlicense — *confirm via `cargo-deny` / `cargo-about` in CI*) | `bytes`, `cesu8`, `cfg-if`, `combine`, `jni-sys`, `log`, `memchr`, `proc-macro2`, `quote`, `same-file`, `syn`, `thiserror`, `unicode-ident`, `walkdir` |

---

## 4. Bundled Assets, Icons & Third-Party Code Snippets

| Asset / Component | Path(s) | Copyright / Author | License | Status |
| --- | --- | --- | --- | --- |
| **Unicode CLDR v48 Emoji Data** | `app/src/main/assets/ime/media/emoji/*.txt` | Copyright © 1991–2026 Unicode, Inc. | **Unicode-3.0** | Verified; explicit notice added to `app/src/main/config/` |
| **AOSP Drawables & Icon Paths** | `ic_accessibility_one_handed.xml`, `inline_autofill_chip_bg.xml`, `KeyboardForwardDelete.kt` | Copyright 2020–2025 The Android Open Source Project | Apache-2.0 | Verified |
| **AOSP MIME Comparison Helper** | `ClipboardManager.kt` (`compareMimeTypes`) | The Android Open Source Project | Apache-2.0 | Verified |
| **Google Material Icons** | Material icons in Compose & drawables | Google Inc. | Apache-2.0 | Verified (`app/src/main/config/libraries/google-material-icons.json`) |
| **Pictogrammers Material Icons** | `ic_incognito.xml` (Christopher Schreiner), `ic_incognito_off.xml` (nilsfast) | Pictogrammers Icon Group | Apache-2.0 | Verified (`app/src/main/config/libraries/pictogrammers-material-icons.json`) |
| **Snygg Themes & Keyboard JSON Layouts** | `app/src/main/assets/ime/{theme,keyboard}/` | The FlorisBoard Contributors | Apache-2.0 | Verified |
| **Contributor Covenant v2.1** | `CODE_OF_CONDUCT.md` | Ethical Source / Contributor Covenant | CC BY 4.0 | Adapted for Akshar |
| **Roboto Light (Staging Only)** | `fastlane/staging/fonts/Roboto-Light.ttf` | Copyright 2011 The Roboto Project Authors | SIL OFL 1.1 | Upstream screenshot staging only; **not** packaged in APK |

---

## 5. Upstream Assets Flagged for Audit Remediation (Before Public Release)

Our Phase 0 provenance audit identified two inherited upstream binary/data assets with incomplete or conflicting license provenance. **Neither asset will ship in a public Akshar release without remediation:**

1. **`app/src/main/assets/ime/languagepack/org.florisboard.hanshapebasedbasicpack/han.sqlite3` (7.43 MB)**
   - **Issue:** Its `extension.json` declares `"license": "apache-2.0"`, while upstream `LANGUAGEPACKS-CHINESE.md` cites `fcitx5-table-extra` under **GPL-3.0-or-later** and the database contains `cangjielarge`, `boshiamy`, and `zhengma` tables with unclear/conflicting provenance.
   - **Remediation:** Scheduled for **removal in Phase 1 (Days 2–7)** — eliminates license conflict and reduces APK size by ~7.4 MB.

2. **`app/src/main/assets/ime/dict/data.json` (808 KB)**
   - **Issue:** Raw JSON list of 49,981 English words with frequency values `128..255` committed upstream without documented source or license provenance.
   - **Remediation:** Scheduled for **replacement in Phase 2 (Week 2)** with a documented, openly licensed English frequency dictionary (e.g., SCOWL / Wiktionary-derived wordlist) with full provenance recorded in [docs/DATA_SOURCES.md](docs/DATA_SOURCES.md).
