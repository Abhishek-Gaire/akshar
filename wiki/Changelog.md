# Changelog

All notable changes to **Akshar (अक्षर)** are tracked canonically in [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) following [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## Recent Changes

<!-- AKSHAR:GENERATED:START id="changelog-recent" -->
### [Unreleased]

See [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) for complete details.

### [0.7.0-alpha.1] - 2026-12-20

- Updated `projectApplicationId=org.projectakshar.keyboard`, `projectVersionCode=7`, and `projectVersionName=0.7.0-alpha.1` in `gradle.properties` (keeping internal `namespace = "dev.patrickgold.florisboard"` in `app/build.gradle.kts` unchanged), and updated `.github/workflows/release.yml`, SBOM scripts/tests, Wiki generator/tests, website, and active documentation to use `org.projectakshar.keyboard` consistently.
- Restricted `.github/workflows/play-aab.yml` strictly to the **Strict Offline Edition (`edition=offline`)** matching Google Play Console policy, asserting `package="org.projectakshar.keyboard"`, zero `android.permission.INTERNET`, and zero `android.permission.RECORD_AUDIO` on the merged `offlineRelease` manifest.
- Added transient Maven Central HTTP 429 retry resilience to signed release APK builds in `.github/workflows/release.yml` (superseding the unpublished `v0.6.0-alpha.1` tag attempt).

*Full history: [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md)*
<!-- AKSHAR:GENERATED:END id="changelog-recent" -->

---

## Related Wiki Pages & Source Links

- **Wiki:** [Releases](Releases) · [Development Progress](Development-Progress) · [Roadmap](Roadmap)
- **Repository:** [`CHANGELOG.md`](https://github.com/Rajsitaula/akshar/blob/main/CHANGELOG.md) · [Release Notes (`v0.4.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.4.0-alpha.1.md) · [Release Notes (`v0.3.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.3.0-alpha.1.md) · [Release Notes (`v0.2.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.2.0-alpha.1.md) · [Release Notes (`v0.1.0-alpha.1`)](https://github.com/Rajsitaula/akshar/blob/main/.github/release-notes/v0.1.0-alpha.1.md)
