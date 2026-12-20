"""Classify changed paths; unknown paths conservatively validate everything."""
import os
import subprocess

def classify(paths):
    affected = set()
    for path in paths:
        if path.startswith(("website/", "deploy/rajlab/", "scripts/ci/smoke-web", "scripts/ci/publish-web")):
            affected.add("website")
        elif path.startswith(("app/", "lib/", "libnative/", "fastlane/", "tools/dict-pipeline/")):
            affected.add("android")
        elif path.startswith("ios/"):
            affected.add("ios")
        elif path.startswith(("core/", "gradle/", "specs/", "corpus/", "benchmarks/", "sdk/", "tools/sbom/")) or path in ("gradlew", "gradlew.bat", "gradle.properties", "build.gradle.kts", "settings.gradle.kts"):
            affected.update(("android", "ios", "website"))
        elif path.startswith(("docs/", "wiki/", "scripts/wiki/", "scripts/project/")) or path.endswith(".md") or path.startswith(".github/release-notes/"):
            pass
        else:
            affected.update(("android", "ios", "website"))
    return affected

def main():
    base = os.environ.get("BASE", "")
    try:
        if not base or set(base) == {"0"}:
            raise ValueError("No usable base")
        raw = subprocess.check_output(["git", "diff", "--name-only", "--no-renames", "-z", base, "HEAD"])
        affected = classify(raw.decode("utf-8").strip("\0").split("\0"))
    except (ValueError, subprocess.CalledProcessError, UnicodeError):
        affected = {"android", "ios", "website"}
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as out:
        for key in ("android", "ios", "website"):
            print(f"{key}={'true' if key in affected else 'false'}", file=out)

if __name__ == "__main__":
    main()
