#!/usr/bin/env python3
"""Isolated mocked regressions for tools/ci/gradle-release.sh; no network, Gradle or Android."""
import hashlib
import os
import pathlib
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "tools/ci/gradle-release.sh"
FAKE_GRADLE = """#!/usr/bin/env python3
import os, pathlib, sys
args = sys.argv[1:]
with pathlib.Path(os.environ["FAKE_GRADLE_LOG"]).open("a", encoding="utf-8") as log:
    log.write(" ".join(args) + "\\n")
offline = "--offline" in args
if offline:
    sys.stdout.write(os.environ.get("FAKE_GRADLE_OFFLINE_OUT", "BUILD SUCCESSFUL\\n"))
    sys.exit(int(os.environ.get("FAKE_GRADLE_OFFLINE_RC", "0")))
sys.stdout.write(os.environ.get("FAKE_GRADLE_ONLINE_OUT", "BUILD SUCCESSFUL\\n"))
sys.exit(int(os.environ.get("FAKE_GRADLE_ONLINE_RC", "0")))
"""
FAKE_SLEEP = """#!/usr/bin/env bash
printf '%s\\n' "$*" >> "$FAKE_SLEEP_LOG"
"""
PLUGIN_NOT_FOUND = (
    "Plugin [id: 'com.android.application', version: '8.7.3', apply: false] was not found in any of the following sources:\\n"
    "Plugin Repositories (could not resolve plugin artifact 'com.android.application:com.android.application.gradle.plugin:8.7.3')\\n"
    "BUILD FAILED\\n"
)
COMPILE_FAILURE = "e: app/Foo.kt:1:1 Unresolved reference: missing\\nBUILD FAILED\\n"
TRANSIENT_FAILURE = (
    "Could not resolve com.example:release-probe:1.0.\\n"
    "Received status code 429 from server: Too Many Requests\\n"
    "BUILD FAILED\\n"
)


class GradleReleaseRecoveryTests(unittest.TestCase):
    def write_cache(self, cache_home, corrupt=False):
        data = b"wriggle-release-cache-fixture"
        digest = hashlib.sha1(data).hexdigest()
        path = cache_home / "caches/modules-2/files-2.1/example/module/1.0" / digest / "artifact.bin"
        path.parent.mkdir(parents=True)
        path.write_bytes(data + (b"tampered" if corrupt else b""))

    def run_case(self, cache="none", offline_rc=0, offline_out=None, online_rc=0, online_out=None):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        base = pathlib.Path(temp.name)
        bindir = base / "bin"
        bindir.mkdir()
        for name, content in (("gradle", FAKE_GRADLE), ("sleep", FAKE_SLEEP)):
            path = bindir / name
            path.write_text(content, encoding="utf-8")
            path.chmod(0o755)
        cache_home = base / "cache"
        cache_home.mkdir()
        if cache == "valid":
            self.write_cache(cache_home)
        elif cache == "corrupt":
            self.write_cache(cache_home, corrupt=True)
        runner_temp = base / "runner"
        runner_temp.mkdir()
        gradle_log = base / "gradle-calls.log"
        sleep_log = base / "sleep-calls.log"
        env = os.environ.copy()
        env.update(
            PATH=str(bindir) + os.pathsep + env.get("PATH", ""),
            RUNNER_TEMP=str(runner_temp),
            GRADLE_USER_HOME=str(cache_home),
            FAKE_GRADLE_LOG=str(gradle_log),
            FAKE_SLEEP_LOG=str(sleep_log),
            FAKE_GRADLE_OFFLINE_RC=str(offline_rc),
            FAKE_GRADLE_OFFLINE_OUT=offline_out if offline_out is not None else "BUILD SUCCESSFUL\\n",
            FAKE_GRADLE_ONLINE_RC=str(online_rc),
            FAKE_GRADLE_ONLINE_OUT=online_out if online_out is not None else "BUILD SUCCESSFUL\\n",
        )
        result = subprocess.run(
            ["bash", str(SCRIPT)], cwd=str(ROOT), env=env, capture_output=True, text=True, timeout=20
        )
        calls = gradle_log.read_text(encoding="utf-8").splitlines() if gradle_log.exists() else []
        sleeps = sleep_log.read_text(encoding="utf-8").splitlines() if sleep_log.exists() else []
        evidence = runner_temp / "wriggle-gradle-evidence"
        return result, calls, sleeps, evidence

    def assert_safe_arguments(self, calls):
        for call in calls:
            self.assertIn(":app:assembleRelease", call)
            self.assertIn("--no-daemon", call)
            self.assertIn("--max-workers=2", call)
            self.assertNotIn("--refresh-dependencies", call)

    def test_empty_cache_uses_bounded_online_without_offline(self):
        result, calls, sleeps, evidence = self.run_case("none", offline_rc=1, offline_out="MUST NOT RUN\\n")
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(len(calls), 1)
        self.assertNotIn("--offline", calls[0])
        self.assert_safe_arguments(calls)
        self.assertEqual(sleeps, [])
        self.assertIn("empty", result.stdout)
        self.assertIn("attempt 1", (evidence / "status.txt").read_text(encoding="utf-8"))
        self.assertIn("0 files OK", (evidence / "cache-before.txt").read_text(encoding="utf-8"))

    def test_missing_offline_plugin_dependency_recovers_online(self):
        result, calls, sleeps, evidence = self.run_case(
            "valid", offline_rc=1, offline_out=PLUGIN_NOT_FOUND, online_rc=0
        )
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(len(calls), 2)
        self.assertIn("--offline", calls[0])
        self.assertNotIn("--offline", calls[1])
        self.assert_safe_arguments(calls)
        self.assertEqual(sleeps, [])
        self.assertIn("attempt 1", (evidence / "status.txt").read_text(encoding="utf-8"))

    def test_successful_warm_cache_build_does_not_go_online(self):
        result, calls, sleeps, evidence = self.run_case("valid", offline_rc=0)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(len(calls), 1)
        self.assertIn("--offline", calls[0])
        self.assert_safe_arguments(calls)
        self.assertEqual(sleeps, [])
        self.assertIn("from checked cache", (evidence / "status.txt").read_text(encoding="utf-8"))
        self.assertIn("1 files OK", (evidence / "cache-after.txt").read_text(encoding="utf-8"))

    def test_corrupted_cache_is_rejected_before_gradle(self):
        result, calls, sleeps, evidence = self.run_case("corrupt", offline_rc=0)
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(calls, [])
        self.assertIn("Dependency cache checksum mismatch", result.stdout + result.stderr)
        self.assertFalse((evidence / "status.txt").exists())
        self.assertNotIn("files OK", result.stdout)

    def test_deterministic_compilation_failure_is_not_retried(self):
        result, calls, sleeps, evidence = self.run_case(
            "valid", offline_rc=1, offline_out=COMPILE_FAILURE, online_rc=0
        )
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(len(calls), 1)
        self.assertIn("--offline", calls[0])
        self.assert_safe_arguments(calls)
        self.assertEqual(sleeps, [])
        self.assertFalse((evidence / "status.txt").exists())
        cold, cold_calls, cold_sleeps, cold_evidence = self.run_case(
            "none", offline_rc=0, online_rc=1, online_out=COMPILE_FAILURE
        )
        self.assertNotEqual(cold.returncode, 0)
        self.assertEqual(len(cold_calls), 1)
        self.assertNotIn("--offline", cold_calls[0])
        self.assert_safe_arguments(cold_calls)
        self.assertEqual(cold_sleeps, [])
        self.assertFalse((cold_evidence / "status.txt").exists())

    def test_transient_retry_budget_exhaustion(self):
        result, calls, sleeps, evidence = self.run_case(
            "none", offline_rc=0, online_rc=1, online_out=TRANSIENT_FAILURE
        )
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(len(calls), 3)
        self.assertTrue(all("--offline" not in call for call in calls))
        self.assert_safe_arguments(calls)
        self.assertEqual(sleeps, ["20", "60"])
        self.assertIn("retry budget exhausted", result.stdout + result.stderr)
        self.assertFalse((evidence / "status.txt").exists())


if __name__ == "__main__":
    unittest.main(verbosity=2)
