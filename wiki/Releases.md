# Releases

Official Android pre-release APKs and SHA-256 checksums for **Akshar (अक्षर)** are built automatically via GitHub Actions ([`.github/workflows/release.yml`](https://github.com/Rajsitaula/akshar/blob/main/.github/workflows/release.yml)) and published on **[GitHub Releases](https://github.com/Rajsitaula/akshar/releases)**.

> [!WARNING]
> **Early Alpha Pre-Releases:** Current releases are debug-signed Android Alpha previews (`org.akshar.keyboard.debug`) intended for physical-device testing and community feedback. They are **not yet production-ready**. They install cleanly side-by-side alongside FlorisBoard, Google Gboard, and other keyboards.

---

## Release History

<!-- AKSHAR:GENERATED:START id="releases-table" -->
| Tag | Channel | Published | Verified Assets | Release Notes |
| :--- | :--- | :--- | :--- | :--- |
| [`v0.4.0-alpha.1`](https://github.com/Rajsitaula/akshar/releases/tag/v0.4.0-alpha.1) | Pre-Release | 2026-12-19 | [`SHA256SUMS.txt`](https://github.com/Rajsitaula/akshar/releases/download/v0.4.0-alpha.1/SHA256SUMS.txt) (209 B)<br>[`akshar-v0.4.0-alpha.1-full-debug.apk`](https://github.com/Rajsitaula/akshar/releases/download/v0.4.0-alpha.1/akshar-v0.4.0-alpha.1-full-debug.apk) (34.7 MB)<br>[`akshar-v0.4.0-alpha.1-offline-debug.apk`](https://github.com/Rajsitaula/akshar/releases/download/v0.4.0-alpha.1/akshar-v0.4.0-alpha.1-offline-debug.apk) (34.7 MB) | [`v0.4.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.4.0-alpha.1.md) |
| [`v0.3.0-alpha.1`](https://github.com/Rajsitaula/akshar/releases/tag/v0.3.0-alpha.1) | Pre-Release | 2026-12-19 | [`SHA256SUMS.txt`](https://github.com/Rajsitaula/akshar/releases/download/v0.3.0-alpha.1/SHA256SUMS.txt) (209 B)<br>[`akshar-v0.3.0-alpha.1-full-debug.apk`](https://github.com/Rajsitaula/akshar/releases/download/v0.3.0-alpha.1/akshar-v0.3.0-alpha.1-full-debug.apk) (34.0 MB)<br>[`akshar-v0.3.0-alpha.1-offline-debug.apk`](https://github.com/Rajsitaula/akshar/releases/download/v0.3.0-alpha.1/akshar-v0.3.0-alpha.1-offline-debug.apk) (33.9 MB) | [`v0.3.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.3.0-alpha.1.md) |
| [`v0.2.0-alpha.1`](https://github.com/Rajsitaula/akshar/releases/tag/v0.2.0-alpha.1) | Pre-Release | 2026-12-19 | [`SHA256SUMS.txt`](https://github.com/Rajsitaula/akshar/releases/download/v0.2.0-alpha.1/SHA256SUMS.txt) (209 B)<br>[`akshar-v0.2.0-alpha.1-full-debug.apk`](https://github.com/Rajsitaula/akshar/releases/download/v0.2.0-alpha.1/akshar-v0.2.0-alpha.1-full-debug.apk) (33.6 MB)<br>[`akshar-v0.2.0-alpha.1-offline-debug.apk`](https://github.com/Rajsitaula/akshar/releases/download/v0.2.0-alpha.1/akshar-v0.2.0-alpha.1-offline-debug.apk) (33.6 MB) | [`v0.2.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.2.0-alpha.1.md) |
| [`v0.1.0-alpha.1`](https://github.com/Rajsitaula/akshar/releases/tag/v0.1.0-alpha.1) | Pre-Release | 2026-12-19 | [`SHA256SUMS.txt`](https://github.com/Rajsitaula/akshar/releases/download/v0.1.0-alpha.1/SHA256SUMS.txt) (209 B)<br>[`akshar-v0.1.0-alpha.1-full-debug.apk`](https://github.com/Rajsitaula/akshar/releases/download/v0.1.0-alpha.1/akshar-v0.1.0-alpha.1-full-debug.apk) (32.9 MB)<br>[`akshar-v0.1.0-alpha.1-offline-debug.apk`](https://github.com/Rajsitaula/akshar/releases/download/v0.1.0-alpha.1/akshar-v0.1.0-alpha.1-offline-debug.apk) (32.9 MB) | [`v0.1.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.1.0-alpha.1.md) |

*Data fetched from GitHub Releases API (drafts excluded; only uploaded non-empty assets linked). Full index: [GitHub Releases](https://github.com/Rajsitaula/akshar/releases).*
<!-- AKSHAR:GENERATED:END id="releases-table" -->

*(Note: Historical Git tags from `v0.1.0` through `v0.6.0-alpha02` without Akshar's `-alpha.N` suffix are preserved upstream FlorisBoard tags retained from baseline commit `2a44855c` for transparent Git history.)*

---

## Choosing Between Strict Offline and Full APKs

Every Android release ships two clearly named APKs from the same source tree:

1. **`akshar-<tag>-offline-debug.apk` (Recommended - Strict Offline Edition):**
   - CI-verified **zero `INTERNET`** and **zero `RECORD_AUDIO`** permissions in the merged `AndroidManifest.xml`.
   - Includes 100% offline Bakaman, Romanized Nepali, Direct Alphabet, English QWERTY, 50k Nepali + 58k English dictionaries, personal dictionary, offline handwriting, text editing panel, and Nepali utilities.
2. **`akshar-<tag>-full-debug.apk` (Full Edition):**
   - Same 100% offline core typing, dictionaries, handwriting, and Nepali utilities.
   - Adds optional in-IME **Voice Typing** (`RECORD_AUDIO` declared exclusively in `app/src/full/AndroidManifest.xml`, blocked in password fields) and serves as the home for future opt-in connected features.

---

## Verifying APK Checksums & Upgrading Alpha Builds

Before installing, verify the downloaded `.apk` against `SHA256SUMS.txt` from the GitHub Release page:

```bash
sha256sum -c SHA256SUMS.txt
```

> [!NOTE]
> **Upgrading Between Debug-Signed Alpha Builds:** Because Alpha builds are currently signed with ephemeral CI Android debug keys, Android may refuse an in-place upgrade from `v0.1.0-alpha.1` to `v0.2.0-alpha.1`. If installation reports a package signature conflict, uninstall the previous `Akshar Debug` build first (exporting any personal dictionary entries beforehand if desired), then install the new APK. Dedicated release signing keys will be established by the project owner prior to Beta / Stable v1.0.

---

## Release Automation & Quality Gates

How `.github/workflows/release.yml` publishes releases on `v*` tag pushes:
1. Sets up the exact pinned Android/JDK/NDK/CMake/Rust toolchain.
2. Runs `:core:nepali-linguistics:jvmTest`, `:lib:kotlin:test`, `:app:testOfflineDebugUnitTest`, and `:app:testFullDebugUnitTest`.
3. Builds `assembleOfflineDebug` and `assembleFullDebug`.
4. **Hard privacy gate:** Inspects `app/build/intermediates/merged_manifests/offlineDebug/.../AndroidManifest.xml` and fails the release if `INTERNET` or `RECORD_AUDIO` appears anywhere.
5. Generates `SHA256SUMS.txt` and attaches `.github/release-notes/<tag>.md` to the GitHub Release.

Future distribution channels planned for Stable v1.0 (Phase 5): **GitHub Releases** (release-signed APKs), **F-Droid** (Strict Offline Edition), and **Google Play** (subject to owner signing & store approval); followed by **TestFlight / Apple App Store** for iOS (Phases 6–8).

---

## Related Wiki Pages & Source Links

- **Wiki:** [Installation](Installation) · [Changelog](Changelog) · [Development Progress](Development-Progress) · [Roadmap](Roadmap) · [Troubleshooting](Troubleshooting)
- **Repository:** [GitHub Releases](https://github.com/Rajsitaula/akshar/releases) · [`.github/workflows/release.yml`](https://github.com/Rajsitaula/akshar/blob/main/.github/workflows/release.yml) · [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md)
