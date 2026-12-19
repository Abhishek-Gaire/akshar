# Generated / Provisional Datasets (`corpus/datasets/generated/`)

Datasets tracked under the **`generated`** tier are provisional, heuristic, bootstrapped, or programmatically generated linguistic assets.

## Strict Prohibition on Silent Production Merging
> **HARD POLICY:** Assets in the `generated` tier MUST NEVER be silently merged into `human-verified` datasets or production dictionary packages.

1. `tools/corpus/akshar_corpus.py merge` **refuses** `generated` inputs by default (`--allow-tiers human-verified,imported`). Including any `generated` dataset requires explicitly passing `--include-provisional`, which permanently stamps `"contains_provisional": true` and downgrades the merged manifest's `verification_tier` and `verification_status` so provisional data can never masquerade as verified data.
2. `tools/corpus/akshar_corpus.py validate` fails immediately if any `generated` record or manifest claims `verification_status: "human-verified"` or resides inside `corpus/datasets/human-verified/`.

## Currently Tracked Generated Asset
| Dataset ID | Location | License | Records | Status |
| :--- | :--- | :--- | ---: | :--- |
| `akshar-starter-lexicon-v1` | `core/nepali-linguistics/src/commonMain/kotlin/org/akshar/linguistics/Lexicon*.kt` | `Apache-2.0` | `1,575` unique words + `110` bigrams | **Provisional / auto-generated** Phase 1 offline fallback lexicon. Designed to be augmented or superseded by verified external dictionaries (`mpp-ne-np-v1`, future owner/community datasets). |

## Promotion Path
A generated candidate dataset can only move to `human-verified` after **every single record** is independently audited and signed off by native Nepali linguistic reviewers per `docs/CORPUS_GOVERNANCE.md`, exported under a new dataset ID, and re-manifested with human reviewer provenance.
