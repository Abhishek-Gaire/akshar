# Imported Third-Party Datasets (`corpus/datasets/imported/`)

Datasets tracked under the **`imported`** trust tier originate from external, license-audited open-source linguistic projects.

## Reference-Without-Duplication Policy
To keep Git history lean and maintain a single source of truth, large compiled dictionary TSVs are **not duplicated** inside `corpus/datasets/imported/`. Instead, manifests in `corpus/manifests/` reference the verified build outputs and cryptographic provenance manifests in `app/src/main/assets/ime/dict/`:

| Dataset ID | Locale | Upstream Source | License | Records | Reference Path |
| :--- | :--- | :--- | :--- | ---: | :--- |
| `mpp-ne-np-v1` | `ne-NP` | Madan Puraskar Pustakalaya (MPP) / LibreOffice `ne_NP` Hunspell + deterministic affix expansion + 68 living essentials | `LGPL-2.1-only` (separable data pack) | `50,000` | `app/src/main/assets/ime/dict/ne_NP/akshar_ne_v1.tsv` (`PROVENANCE.json`) |
| `scowl-en-us-v1` | `en-US` | Kevin Atkinson SCOWL `en_US` Size 60 + Ispell BSD affix rules via LibreOffice | `SCOWL-Permissive` (`MIT`) | `58,000` | `app/src/main/assets/ime/dict/en_US/akshar_en_v1.tsv` (`PROVENANCE.json`) |

## Honest Provenance Notes
- Both imported dictionaries currently carry **provisional frequency weights** (`"provisional_frequencies": true`) pending future empirical calibration against legally cleared open corpora (e.g., AI4Bharat IndicCorp `MIT` / Leipzig Corpora `CC-BY-4.0`, shipping aggregate statistics only).
- **License Preservation:** Upstream licenses (`LGPL-2.1-only`, `SCOWL-Permissive` / `MIT`) are strictly preserved. `LGPL-2.1-only` linguistic data is NEVER copied into `Apache-2.0` Kotlin/Swift source files.
- **Rebuild Recipe:** See `tools/dict-pipeline/build_dictionaries.py` and `tools/dict-pipeline/sources.json`.
