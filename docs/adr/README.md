# Architecture Decision Records (ADRs)

This directory records the foundational architectural, licensing, platform, and distribution decisions for **Akshar (अक्षर)** - *"Your language. Your keyboard. Your privacy."*

Each ADR explicitly separates **Verified Findings** (facts confirmed directly in this repository, Git history, or platform SDK specifications) from **Assumptions & Targets** (engineering goals, budgets, or pending owner approvals that must be validated as implementation progresses).

## Decision Index

| ID | Title | Status | Date | Scope |
| :--- | :--- | :--- | :--- | :--- |
| [ADR-0001](./0001-upstream-base-selection.md) | Upstream FlorisBoard Base Commit Selection (`2a44855c`) | Accepted | 2026-12-19 | Upstream provenance, baseline commit, sync & cherry-pick strategy |
| [ADR-0002](./0002-shared-cross-platform-linguistic-core.md) | Shared Cross-Platform Linguistic Core (`:core:nepali-linguistics` in Kotlin Multiplatform) | Accepted | 2026-12-19 | Cross-platform Nepali engine (Android + iOS), KMP vs Rust vs C++ |
| [ADR-0003](./0003-branding-and-coexistence.md) | Akshar Branding, Working Package Identity, Coexistence, and Upstream Attribution | Accepted (Working Dev ID; Production Pending Owner Approval) | 2026-12-19 | Application ID, deep links, namespace retention, Apache-2.0 attribution |
| [ADR-0004](./0004-distribution-variants-offline-vs-full.md) | Dual Distribution Variants (`offline` vs `full` Product Flavors) | Accepted | 2026-12-19 | Privacy-first FOSS/F-Droid variant vs opt-in online/ML feature variant |
| [ADR-0005](./0005-nikit-transliteration-integration.md) | Integrating Ideas and Models from NikitHamal/transliteration (Phased Two-Track Strategy) | Proposed (Pending Owner Approval) | 2026-12-21 | Model-free rule transfer for all editions; feature-flagged neural fallback outside F-Droid pending provenance |

## Status Definitions

| Status | Meaning |
| :--- | :--- |
| **Proposed** | Under discussion; not yet binding for implementation. |
| **Accepted** | Approved architectural baseline; implementation must follow this decision unless amended. |
| **Superseded** | Replaced by a newer ADR (linked directly in the header). |
| **Deprecated** | No longer applicable due to changed project scope or removed subsystem. |

## Related Architecture Documents

- [Upstream Provenance & Sync Guide](../UPSTREAM.md)
- [System Architecture](../ARCHITECTURE.md)
- [iOS Feasibility & Planned Architecture](../IOS.md)
- [Android Compatibility & Device Matrix](../COMPATIBILITY.md)
- [UI/UX Design System](../UI_UX_DESIGN.md)
- [NikitHamal/transliteration Feasibility Study](../research/NIKIT_TRANSLITERATION_FEASIBILITY.md)

## Creating a New ADR

1. Assign the next sequential four-digit number: `NNNN-short-kebab-title.md`.
2. Include these mandatory sections:
   - **Metadata Header** (`Status`, `Date`, `Deciders`, `Related Docs`)
   - **Context**
   - **Verified Findings vs. Assumptions & Targets**
   - **Options Considered**
   - **Decision**
   - **Consequences & Mitigations**
3. Add the new record to the Decision Index table above.
4. Never silently overwrite a historical accepted decision - write a superseding ADR and link both records.
