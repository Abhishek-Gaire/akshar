🌐 **Language:** **English** | [नेपाली](Installation-ne)

# Installing Akshar (अक्षर)

Akshar Keyboard is currently distributed as **Android Alpha pre-release APKs** directly through GitHub Releases (no account or login required).

> [!NOTE]
> **Alpha Software Notice:** Akshar is in active early development and is **not yet production-ready**. Debug pre-releases use package ID `org.projectakshar.keyboard.debug` so they install cleanly side-by-side with Gboard, FlorisBoard, and future stable Akshar releases.

---

## System Requirements

| Platform | Requirement / Status |
| :--- | :--- |
| **Android** | Android 8.0 Oreo or newer (`minSdk = 26`, `targetSdk = 36`) |
| **Package ID (Alpha Debug)** | `org.projectakshar.keyboard.debug` *(coexists with FlorisBoard and Gboard)* |
| **Package ID (Planned Stable)** | `org.projectakshar.keyboard` *(proposed production ID, subject to store availability)* |
| **Google Play / F-Droid** | **Planned** for Beta / v1.0 - not yet listed on Google Play or F-Droid |
| **iOS** | **Planned** - shared KMP engine (`NepaliLinguisticsKit.xcframework`) builds and passes tests on macOS CI; native Swift keyboard app is not yet available on TestFlight or App Store ([iOS Development](iOS-Development)) |

---

## Choosing Your Edition: Strict Offline vs. Full

Akshar builds two Android flavors from the same open-source codebase ([ADR-0004](https://github.com/Rajsitaula/akshar/blob/main/docs/adr/0004-distribution-variants-offline-vs-full.md)):

| Comparison | Strict Offline Edition (`offline`) *(Recommended)* | Full Edition (`full`) |
| :--- | :--- | :--- |
| **`INTERNET` permission** | **ABSENT** *(CI-verified on merged manifest)* | **ABSENT today** *(reserved strictly for future opt-in connected features)* |
| **`RECORD_AUDIO` permission** | **ABSENT** *(CI-verified on merged manifest)* | **Declared** *(opt-in runtime prompt for Voice Typing only)* |
| **Core Nepali & English Typing** | 100% Offline | 100% Offline |
| **Bakaman, Romanized, Alphabet, QWERTY** | Included | Included |
| **Dictionaries, Predictions, Personal Dictionary** | Included (100% Offline) | Included (100% Offline) |
| **Handwriting, Text Editing, BS Date, Preeti Tools** | Included (100% Offline) | Included (100% Offline) |
| **In-IME Voice Typing (`ne-NP` / `en-US`)** | Not included *(shows strict-offline privacy notice + system voice IME handoff)* | Included *(explicit tap-to-speak; blocked in password fields)* |
| **Ads, Telemetry, Accounts** | **Zero** | **Zero** |

> [!TIP]
> **Which should I pick?** Choose the **Strict Offline Edition** if you want cryptographic/manifest proof that the keyboard can never access the internet or microphone. Choose the **Full Edition** if you want built-in Voice Typing (`ne-NP` / `en-US`) - core typing remains 100% offline in both editions.

---

## Verified Releases & Direct Downloads

<!-- AKSHAR:GENERATED:START id="installation-releases" -->
- **Minimum Android Version:** Android 8.0+ (`minSdk` `26`) · Current repository version: `0.7.0-alpha.1` *(Early Alpha - not yet production-ready)*.
- **Official Releases Page:** [GitHub Releases](https://github.com/Rajsitaula/akshar/releases) · Release workflow: [`.github/workflows/release.yml`](https://github.com/Rajsitaula/akshar/blob/main/.github/workflows/release.yml).

| Tag | Channel | Release Notes (Repository) | Releases Index |
| :--- | :--- | :--- | :--- |
| `v0.7.0-alpha.1` | Pre-Release | [`v0.7.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.7.0-alpha.1.md) | [GitHub Releases](https://github.com/Rajsitaula/akshar/releases) |
| `v0.6.0-alpha.1` | Pre-Release | [`v0.6.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.6.0-alpha.1.md) | [GitHub Releases](https://github.com/Rajsitaula/akshar/releases) |
| `v0.5.0-alpha.1` | Pre-Release | [`v0.5.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.5.0-alpha.1.md) | [GitHub Releases](https://github.com/Rajsitaula/akshar/releases) |
| `v0.4.0-alpha.1` | Pre-Release | [`v0.4.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.4.0-alpha.1.md) | [GitHub Releases](https://github.com/Rajsitaula/akshar/releases) |
| `v0.3.0-alpha.1` | Pre-Release | [`v0.3.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.3.0-alpha.1.md) | [GitHub Releases](https://github.com/Rajsitaula/akshar/releases) |
| `v0.2.0-alpha.1` | Pre-Release | [`v0.2.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.2.0-alpha.1.md) | [GitHub Releases](https://github.com/Rajsitaula/akshar/releases) |
| `v0.1.0-alpha.1` | Pre-Release | [`v0.1.0-alpha.1.md`](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.1.0-alpha.1.md) | [GitHub Releases](https://github.com/Rajsitaula/akshar/releases) |

*Verify APK checksums with `sha256sum -c SHA256SUMS.txt` after downloading from [GitHub Releases](https://github.com/Rajsitaula/akshar/releases).*
<!-- AKSHAR:GENERATED:END id="installation-releases" -->

---

## How to Install the APK on Android

### Option A: Direct Install on Your Phone
1. Download either the **Strict Offline** or **Full** `.apk` file from the table above on your Android phone.
2. Open the downloaded `.apk` from your browser downloads or file manager.
3. If Android asks for permission to install apps from your browser/file manager, allow **Install unknown apps** for that browser/file manager (you can turn it back off after installing).
4. Tap **Install**.
5. Open **Akshar (अक्षर)** and follow the onboarding steps in **[Getting Started](Getting-Started)**.

### Option B: Install via `adb` (Computer to Phone)
If you use Android Developer Tools:

```bash
adb install -r akshar-v0.4.0-alpha.1-offline-debug.apk
```

---

## Verifying APK Integrity (`SHA256SUMS.txt`)

Before installing, you can verify that your downloaded APK matches the official GitHub Release checksum:

### On Linux or macOS
```bash
# Download both the APK and SHA256SUMS.txt into the same folder, then run:
sha256sum -c --ignore-missing SHA256SUMS.txt
# macOS alternative:
shasum -a 256 -c --ignore-missing SHA256SUMS.txt
```

### On Windows (PowerShell)
```powershell
Get-FileHash .\akshar-v0.4.0-alpha.1-offline-debug.apk -Algorithm SHA256
Get-Content .\SHA256SUMS.txt
```
Confirm that the SHA-256 hex digest matches byte-for-byte.

---

## Upgrading or Switching Editions

- **Upgrading within the same Alpha series:** Because `offline` and `full` debug APKs share the `org.projectakshar.keyboard.debug` package ID and CI debug signing key within the workflow, you can normally install a newer build directly over an older one - or uninstall the previous debug build first if Android reports a signature mismatch (e.g., when switching between a local developer build and a GitHub Release build).
- **Switching between Strict Offline and Full:** Uninstall `org.projectakshar.keyboard.debug` first if you want a clean permission reset (especially when moving from `full` down to `offline`), then install the desired edition.
- **Want the latest `main` features before a tagged release?** Developers can compile directly from source - see **[Build From Source](Build-From-Source)** or inspect CI build artifacts on [Akshar CI](https://github.com/Rajsitaula/akshar/actions/workflows/android.yml) (GitHub login required for CI workflow artifacts).

---

## Next Steps

- Complete setup & learn the Flag Language Switch: **[Getting Started](Getting-Started)**
- Verify permissions and privacy guarantees: **[Offline & Privacy](Offline-Privacy)**
- Installation error or OEM restriction? Check **[Troubleshooting](Troubleshooting)**
