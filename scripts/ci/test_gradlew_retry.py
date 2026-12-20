import os
import re
import shutil
import stat
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
RETRY_SCRIPT = REPO_ROOT / "scripts" / "ci" / "gradlew-retry.sh"


def find_bash() -> str:
    if sys.platform == "win32":
        for candidate in (
            r"C:\Program Files\Git\bin\bash.exe",
            r"C:\Program Files\Git\usr\bin\bash.exe",
            r"C:\Program Files (x86)\Git\bin\bash.exe",
        ):
            if os.path.isfile(candidate):
                return candidate
    bash = shutil.which("bash")
    if not bash:
        raise RuntimeError("bash executable not found")
    return bash


def to_bash_path(path: Path) -> str:
    resolved = path.resolve()
    if sys.platform == "win32":
        drive = resolved.drive.rstrip(":").lower()
        rest = resolved.as_posix().split(":", 1)[1]
        return f"/{drive}{rest}"
    return str(resolved)


class GradlewRetryTests(unittest.TestCase):
    def _write_fake_gradlew(self, directory: Path, script_body: str) -> Path:
        fake = directory / "fake-gradlew.sh"
        fake.write_text("#!/usr/bin/env bash\n" + script_body, encoding="utf-8", newline="\n")
        fake.chmod(fake.stat().st_mode | stat.S_IXUSR | stat.S_IXGRP | stat.S_IXOTH)
        return fake

    def _run_retry(
        self,
        fake_gradlew: Path,
        args: list[str],
        *,
        max_attempts: int = 3,
        delays: str = "0 0",
        extra_env: dict[str, str] | None = None,
    ) -> subprocess.CompletedProcess[str]:
        env = os.environ.copy()
        env["AKSHAR_GRADLE_CMD"] = to_bash_path(fake_gradlew)
        env["AKSHAR_GRADLE_RETRY_MAX_ATTEMPTS"] = str(max_attempts)
        env["AKSHAR_GRADLE_RETRY_DELAYS"] = delays
        env.pop("GITHUB_ACTIONS", None)
        if extra_env:
            env.update(extra_env)
        return subprocess.run(
            [find_bash(), to_bash_path(RETRY_SCRIPT), *args],
            cwd=str(REPO_ROOT),
            env=env,
            capture_output=True,
            text=True,
            check=False,
        )

    def test_succeeds_on_first_attempt_and_preserves_args_and_log_file(self):
        with tempfile.TemporaryDirectory() as tmp:
            tdir = Path(tmp)
            count_file = tdir / "count.txt"
            log_file = tdir / "nested" / "build.log"
            fake = self._write_fake_gradlew(
                tdir,
                f"""
count=$(($(cat "{to_bash_path(count_file)}" 2>/dev/null || echo 0) + 1))
echo "$count" > "{to_bash_path(count_file)}"
echo "ARGS:$*"
echo "BUILD SUCCESSFUL"
exit 0
""",
            )
            proc = self._run_retry(
                fake,
                ["--log-file", to_bash_path(log_file), "--", "assembleOfflineRelease", "--args=--foo bar"],
            )
            self.assertEqual(proc.returncode, 0, proc.stdout + proc.stderr)
            self.assertEqual(count_file.read_text(encoding="utf-8").strip(), "1")
            self.assertIn("ARGS:assembleOfflineRelease --args=--foo bar", proc.stdout)
            self.assertIn("BUILD SUCCESSFUL", log_file.read_text(encoding="utf-8"))

    def test_retries_on_maven_central_429_and_replaces_log_with_final_attempt(self):
        with tempfile.TemporaryDirectory() as tmp:
            tdir = Path(tmp)
            count_file = tdir / "count.txt"
            log_file = tdir / "apk-build.log"
            fake = self._write_fake_gradlew(
                tdir,
                f"""
count=$(($(cat "{to_bash_path(count_file)}" 2>/dev/null || echo 0) + 1))
echo "$count" > "{to_bash_path(count_file)}"
if [ "$count" -eq 1 ]; then
  echo "> Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/compose-group-mapping/2.3.20/compose-group-mapping-2.3.20.pom'. Received status code 429 from server: Too Many Requests" >&2
  exit 1
fi
echo "BUILD SUCCESSFUL on attempt $count"
exit 0
""",
            )
            proc = self._run_retry(
                fake,
                ["--log-file", to_bash_path(log_file), "--", "assembleOfflineRelease", "assembleFullRelease"],
                extra_env={"GITHUB_ACTIONS": "true"},
            )
            self.assertEqual(proc.returncode, 0, proc.stdout + proc.stderr)
            self.assertEqual(count_file.read_text(encoding="utf-8").strip(), "2")
            self.assertIn("::warning title=Gradle Transient Retry::", proc.stdout)
            final_log = log_file.read_text(encoding="utf-8")
            self.assertIn("BUILD SUCCESSFUL on attempt 2", final_log)
            self.assertNotIn("status code 429", final_log)

    def test_fails_fast_without_retry_on_compile_or_404_error(self):
        with tempfile.TemporaryDirectory() as tmp:
            tdir = Path(tmp)
            for label, err_msg, exit_code in (
                ("compile", "e: file:///app/Main.kt:12:5 Unresolved reference: foo", 1),
                ("not_found", "Could not GET 'https://repo.maven.apache.org/x.pom'. Received status code 404 from server: Not Found", 2),
            ):
                with self.subTest(label=label):
                    count_file = tdir / f"count_{label}.txt"
                    fake = self._write_fake_gradlew(
                        tdir,
                        f"""
count=$(($(cat "{to_bash_path(count_file)}" 2>/dev/null || echo 0) + 1))
echo "$count" > "{to_bash_path(count_file)}"
echo "{err_msg}" >&2
exit {exit_code}
""",
                    )
                    proc = self._run_retry(fake, ["assembleOfflineDebug"])
                    self.assertEqual(proc.returncode, exit_code)
                    self.assertEqual(count_file.read_text(encoding="utf-8").strip(), "1")

    def test_exhausts_max_attempts_on_persistent_503_and_preserves_exit_code(self):
        with tempfile.TemporaryDirectory() as tmp:
            tdir = Path(tmp)
            count_file = tdir / "count.txt"
            fake = self._write_fake_gradlew(
                tdir,
                f"""
count=$(($(cat "{to_bash_path(count_file)}" 2>/dev/null || echo 0) + 1))
echo "$count" > "{to_bash_path(count_file)}"
echo "Could not GET 'https://repo.maven.apache.org/foo.pom'. Received status code 503 from server: Service Unavailable" >&2
exit 42
""",
            )
            proc = self._run_retry(fake, ["assembleOfflineRelease"], max_attempts=3)
            self.assertEqual(proc.returncode, 42)
            self.assertEqual(count_file.read_text(encoding="utf-8").strip(), "3")

    def test_retries_on_socket_timeout_and_validates_cli_usage(self):
        with tempfile.TemporaryDirectory() as tmp:
            tdir = Path(tmp)
            count_file = tdir / "count.txt"
            fake = self._write_fake_gradlew(
                tdir,
                f"""
count=$(($(cat "{to_bash_path(count_file)}" 2>/dev/null || echo 0) + 1))
echo "$count" > "{to_bash_path(count_file)}"
if [ "$count" -eq 1 ]; then
  echo "java.net.SocketTimeoutException: Read timed out" >&2
  exit 1
fi
exit 0
""",
            )
            proc = self._run_retry(fake, [":core:nepali-linguistics:jvmTest"])
            self.assertEqual(proc.returncode, 0, proc.stdout + proc.stderr)
            self.assertEqual(count_file.read_text(encoding="utf-8").strip(), "2")

            missing_args = self._run_retry(fake, [])
            self.assertEqual(missing_args.returncode, 2)

            bad_attempts = self._run_retry(fake, ["help"], max_attempts=0)
            self.assertEqual(bad_attempts.returncode, 2)

    def test_workflows_route_gradle_through_retry_wrapper_and_settings_scopes_repos(self):
        for rel in (
            ".github/workflows/release.yml",
            ".github/workflows/play-aab.yml",
            ".github/workflows/android.yml",
        ):
            content = (REPO_ROOT / rel).read_text(encoding="utf-8")
            self.assertIn("scripts/ci/gradlew-retry.sh", content, f"{rel} should invoke gradlew-retry.sh")
            self.assertIsNone(
                re.search(r"(^|[^\w./-])\./gradlew\b", content, flags=re.MULTILINE),
                f"{rel} still contains a bare ./gradlew invocation",
            )

        settings = (REPO_ROOT / "settings.gradle.kts").read_text(encoding="utf-8")
        self.assertIn("exclusiveContent", settings)
        self.assertIn('includeGroupByRegex("androidx\\\\..*")', settings)
        self.assertIn('includeGroupByRegex("com\\\\.android(\\\\..*)?")', settings)


if __name__ == "__main__":
    unittest.main()
