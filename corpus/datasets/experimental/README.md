# Experimental Datasets (`corpus/datasets/experimental/`)

Datasets in the **`experimental`** tier are unvetted research prototypes, extraction drafts, error-analysis slices, or sandbox experiments.

## Governance Rules
1. **Never Production-Eligible:** `experimental` datasets are strictly blocked from default `merge` and `export-package` pipelines.
2. **Still Subject to Legal & Privacy Hygiene:** Even experimental files committed to the repository MUST respect license boundaries (no proprietary leaks, no `CC-BY-NC` weights/corpora, no raw scraped copyrighted web pages) and MUST pass automated PII screening.
3. **Explicit Labeling:** Every manifest in this tier must set `"verification_tier": "experimental"` and `"verification_status": "experimental-draft"`.
4. **Current Contents:** Empty (no experimental datasets committed yet).
