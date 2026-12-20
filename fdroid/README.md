# Akshar F-Droid Distribution Assets

This directory holds the F-Droid build recipe and documentation for **Akshar (अक्षर)** (`org.projectakshar.keyboard`, Strict Offline Edition).

- [`metadata/org.projectakshar.keyboard.yml`](metadata/org.projectakshar.keyboard.yml): Draft official `fdroiddata` YAML build recipe for future submission to `https://gitlab.com/fdroid/fdroiddata`. **Do not open the upstream F-Droid Merge Request until all compliance checks pass and the project owner explicitly approves submission.**
- Automated self-hosted F-Droid repository workflow: [`.github/workflows/fdroid-repo.yml`](../.github/workflows/fdroid-repo.yml) (publishes to GitHub Pages at `https://rajsitaula.github.io/akshar/fdroid/repo` using a dedicated repository signing key stored exclusively in GitHub Actions Secrets).
- Repository build & landing-page script: [`tools/fdroid/build_pages_repo.py`](../tools/fdroid/build_pages_repo.py).
- Automated compliance validator & tests: [`tools/fdroid/validate_fdroid.py`](../tools/fdroid/validate_fdroid.py) and [`tools/fdroid/test_fdroid.py`](../tools/fdroid/test_fdroid.py).
- Complete setup, signing compatibility matrix, release channels, and submission checklist: [`docs/FDROID.md`](../docs/FDROID.md).
