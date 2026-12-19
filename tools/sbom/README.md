# Akshar CycloneDX 1.5 SBOM & Open-Source Compliance Tooling (`tools/sbom/`)

Pure Python 3 standard-library tooling (zero `pip` dependencies) that generates deterministic, reproducible **CycloneDX 1.5 JSON SBOMs** and audits Akshar's shipped dependencies, assets, notices, and APK packaging.

## Artifacts Generated Per Release / CI Build

| SBOM File | Scope | Primary Inputs |
| :--- | :--- | :--- |
| `akshar-<tag>-offline-<variant>.cdx.json` | Android Strict Offline APK | `:app:exportSbomGraphOffline<Variant>`, APK `aboutlibraries.json`, merged Offline manifest (zero `INTERNET`/`RECORD_AUDIO`), Android ELF Rust crates, `docs/ASSET_PROVENANCE.json` |
| `akshar-<tag>-full-<variant>.cdx.json` | Android Full APK | `:app:exportSbomGraphFull<Variant>`, APK `aboutlibraries.json`, merged Full manifest (`RECORD_AUDIO`), Android ELF Rust crates, `docs/ASSET_PROVENANCE.json` |
| `akshar-<tag>-rust.cdx.json` | Rust Native JNI Bridge (`:lib:native`) | `lib/native/src/main/rust/Cargo.lock` + `Cargo.toml` + `libnative/dummy/Cargo.toml` |
| `akshar-<tag>-website.cdx.json` | Official Website & Akshar Lab | `website/package-lock.json` + `website/package.json` |

## Usage

```bash
# 1. Generate all 4 CycloneDX 1.5 SBOMs + SBOM_SHA256SUMS.txt
python3 tools/sbom/generate_sbom.py all \
  --build-type debug \
  --tag v0.4.0-alpha.1 \
  --output-dir build/sbom

# 2. Validate CycloneDX 1.5 schema, Offline/Full guarantees, asset provenance, and notices
python3 tools/sbom/validate_compliance.py \
  --offline-sbom build/sbom/akshar-v0.4.0-alpha.1-offline-debug.cdx.json \
  --full-sbom build/sbom/akshar-v0.4.0-alpha.1-full-debug.cdx.json \
  --rust-sbom build/sbom/akshar-v0.4.0-alpha.1-rust.cdx.json \
  --website-sbom build/sbom/akshar-v0.4.0-alpha.1-website.cdx.json

# 3. Run automated unit & regression tests
python3 -m unittest -v tools/sbom/test_sbom.py
```

In CI (`.github/workflows/android.yml`) and Releases (`.github/workflows/release.yml`), pass `--offline-gradle-graph`, `--full-gradle-graph`, `--offline-manifest`, `--full-manifest`, `--offline-apk`, and `--full-apk` together with `--require-gradle-graph` so SBOMs capture exact resolved Maven SHA-256 digests, merged manifest permissions, and built APK hashes.
