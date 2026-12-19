# ADR-0003: Akshar Branding, Working Package Identity, Coexistence, and Upstream Attribution

- **Status**: Accepted (Working Development Identity; Production Release Identity Pending Project Owner Approval)
- **Date**: 2026-12-19
- **Deciders**: Akshar Architecture & Platform Engineering (Production IDs deferred to Project Owner)
- **Related Docs**: [UPSTREAM.md](../UPSTREAM.md), [ARCHITECTURE.md](../ARCHITECTURE.md), [UI_UX_DESIGN.md](../UI_UX_DESIGN.md), [ADR-0001](./0001-upstream-base-selection.md)

---

## Context

Akshar is an independent open-source derivative of FlorisBoard hosted at `https://github.com/Rajsitaula/akshar`. To ship responsibly and avoid breaking users who already have FlorisBoard installed, Akshar must satisfy four goals simultaneously:

1. **Clean Side-by-Side Coexistence**: Users and developers must be able to install Akshar alongside FlorisBoard (`release`, `beta`, or `debug`) with zero Android `INSTALL_FAILED_CONFLICTING_PROVIDER` errors, zero deep-link collisions, and distinct IME picker entries.
2. **Clear Brand & Legal Separation**: Akshar carries its own name (**Akshar / अक्षर**), tagline (*"Your language. Your keyboard. Your privacy."*), visual identity, and disclaimer of independence, while honoring every requirement of the [Apache License 2.0](../../LICENSE) and preserving all upstream copyright notices.
3. **Low Upstream Merge Friction**: Cherry-picking security and editor fixes from `upstream/main` ([ADR-0001](./0001-upstream-base-selection.md)) must remain practical without thousands of mechanical import-path conflicts.
4. **No Premature Lock-In of Production Store Identity**: Android's `applicationId` is permanent once published to Google Play or F-Droid. Production package IDs, official domains, organization naming, signing keystores, and publisher accounts must NOT be frozen without explicit project owner approval.

---

## Verified Findings vs. Assumptions & Pending Owner Approvals

### Verified Identifiers (Upstream Baseline `2a44855c` vs. Current Working Akshar Configuration)
Audited from [gradle.properties](../../gradle.properties), [app/build.gradle.kts](../../app/build.gradle.kts), and [app/src/main/AndroidManifest.xml](../../app/src/main/AndroidManifest.xml):
- Upstream `applicationId` was `dev.patrickgold.florisboard` (with `.debug`, `.beta`, `.bench` suffixes); Akshar now parameterizes `applicationId = projectApplicationId` with `projectApplicationId=org.akshar.keyboard.dev` (`projectVersionCode=1`, `projectVersionName=0.1.0-dev`).
- Internal Kotlin `namespace` remains `dev.patrickgold.florisboard`.
- Deep link intent filter on `FlorisAppActivity` has been updated from `ui://florisboard/` to `ui://akshar/` (`scheme="ui"`, `host="akshar"`, `pathPrefix="/"`).
- ContentProvider authorities remain parameterized via `${applicationId}`:
  - `${applicationId}.provider.clipboard` (`ClipboardMediaProvider`)
  - `${applicationId}.provider.file` (`androidx.core.content.FileProvider`)
  - `${applicationId}.androidx-startup` (`androidx.startup.InitializationProvider`)
- Extension import MIME type: `application/vnd.florisboard.extension+zip` (plus `application/octet-stream` browser fallback)
- Addon store metadata in `BuildConfig`: `FLADDONS_STORE_URL = "beta.addons.florisboard.org"` (tracked to decouple so Akshar does not direct users to FlorisBoard's store endpoints as if official).

### Working Development Decisions vs. Pending Project Owner Approvals

| Identity Surface | Current Akshar Decision | Approval State |
| :--- | :--- | :--- |
| **Display Name & Tagline** | **Akshar (अक्षर)** — *"Your language. Your keyboard. Your privacy."* | Approved working brand |
| **Public Git Repository** | `https://github.com/Rajsitaula/akshar` | Verified |
| **Working Android `applicationId`** | `org.akshar.keyboard.dev` (configurable via `projectApplicationId` in [gradle.properties](../../gradle.properties)) | **Temporary working dev ID** — pending owner approval for permanent production ID |
| **Deep Link Scheme / Host** | `ui://akshar/` (updated from `ui://florisboard/`) | Working decision (re-verify if brand domain changes) |
| **Internal Kotlin Namespace (`:app`)** | Retain `dev.patrickgold.florisboard` initially in existing derived files | Accepted to minimize upstream cherry-pick conflicts |
| **New Akshar Modules Namespace** | `org.akshar.*` (e.g., `org.akshar.linguistics`, `org.akshar.feature.*`) | Accepted |
| **Production `applicationId` & iOS Bundle ID** | TBD (e.g., reverse-DNS of approved official domain) | **Blocked on Project Owner approval** |
| **Official Domain & Organization Identity** | TBD | **Blocked on Project Owner approval** |
| **Release Signing Keys & Store Publisher Identity** | TBD (managed securely outside Git by project owner) | **Blocked on Project Owner approval** |

---

## Decision

1. **Configurable Working Application ID (`org.akshar.keyboard.dev`)**:
   - Configure `projectApplicationId=org.akshar.keyboard.dev` in [gradle.properties](../../gradle.properties) and wire `app/build.gradle.kts` to read it for `defaultConfig.applicationId`.
   - Retain distinct build-type suffixes (`.debug`, `.beta`, `.bench`) and flavor suffixes where appropriate so Akshar installs side-by-side with FlorisBoard and across its own variants.
   - Treat `org.akshar.keyboard.dev` explicitly as a **temporary working development identifier**. No public store listing (Google Play, F-Droid, IzzyOnDroid, Apple App Store) may be published under `.dev`; switching to the permanent production `applicationId` requires a single owner-approved change prior to first public store release.

2. **Deep Links & Provider Isolation**:
   - Update all internal app deep links and manifest intent filters from `ui://florisboard/` to `ui://akshar/`.
   - Keep all `ContentProvider` authorities bound to `${applicationId}` (`${applicationId}.provider.clipboard`, `${applicationId}.provider.file`, `${applicationId}.androidx-startup`) so coexistence with FlorisBoard is guaranteed by construction.
   - Ensure Akshar's `FlorisImeService` and `FlorisSpellCheckerService` display the localized Akshar label (`@string/floris_app_name` -> `Akshar` / `अक्षर`) and Akshar launcher/IME iconography in Android's System Settings.

3. **Retain Internal Kotlin Namespace (`dev.patrickgold.florisboard`) Initially**:
   - Do **not** perform a mass package rename of existing upstream Kotlin files in `:app` or `:lib:*` during foundation and v1 development.
   - Place all newly authored Akshar subsystems (`:core:nepali-linguistics`, `:feature:*`) under `org.akshar.*` namespaces, keeping clean architectural boundaries.
   - Revisit internal package renaming in `:app` only if Akshar permanently stops cherry-picking upstream Android IME code.

4. **Strict Apache License 2.0 & Trademark Attribution**:
   - Retain the root [LICENSE](../../LICENSE) (Apache License 2.0) and preserve all existing upstream copyright headers (`The FlorisBoard Contributors`, `Patrick Goldinger`, and third-party contributors) in derived files.
   - Add Akshar copyright notices only to newly created files or meaningfully modified files (appending, never deleting upstream notices).
   - Prominently credit FlorisBoard (`https://florisboard.org`) and open-source dependencies (via `AboutLibraries`) inside the companion app's About screen and README, stating explicitly that Akshar is an independent derivative project and not affiliated with or endorsed by FlorisBoard.
   - Do not reuse FlorisBoard logos, trademarks, or `beta.addons.florisboard.org` store endpoints as Akshar's own branding.

---

## Consequences & Mitigations

### Positive
- Guaranteed zero-collision side-by-side installation with FlorisBoard on every Android version from API 26 to API 36.
- Clean cherry-picking of upstream fixes (e.g., `#3303`, `#3375`, `#3378`, `#3384`) because file paths and Kotlin imports in `:app` remain aligned with upstream.
- Full legal compliance with Apache License 2.0 and respectful upstream stewardship.
- Zero risk of accidentally locking an unapproved package ID into Google Play or F-Droid.

### Negative & Mitigations
- **Internal class/package names still say `florisboard`**: Visible only to developers and Android's internal component name (`org.akshar.keyboard.dev/dev.patrickgold.florisboard.FlorisImeService`), never to end users in the UI. Mitigated by documenting this explicitly for contributors and keeping all user-facing strings, deep links (`ui://akshar/`), icons, and themes 100% Akshar-branded.
- **Pre-release migration from `org.akshar.keyboard.dev` to production ID**: Early alpha/dev testers installing the `.dev` APK will install the production release as a separate app and can migrate settings via Akshar's Backup & Restore archive. Mitigated by documenting `.dev` clearly in pre-release notes and gating production store submission on an explicit Owner Release Sign-Off checklist.
