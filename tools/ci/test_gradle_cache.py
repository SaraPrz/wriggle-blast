#!/usr/bin/env python3
"""Isolated CLI regressions for the real cache verifier; no network or Gradle."""
import hashlib
import pathlib
import subprocess
import sys
import tempfile
import unittest

VERIFIER = pathlib.Path(__file__).with_name("verify-gradle-cache.py")


def payload_with_prefix(prefix):
    for i in range(100000):
        data = f"wriggle-cache-regression-{i}".encode()
        digest = hashlib.sha1(data).hexdigest()
        if digest.startswith(prefix) and digest[len(prefix)] != "0":
            return data, digest
    raise AssertionError("Could not construct deterministic SHA-1 fixture")


class CacheVerifierTests(unittest.TestCase):
    def run_fixture(self, directory, data):
        with tempfile.TemporaryDirectory() as home:
            path = pathlib.Path(home) / "caches/modules-2/files-2.1/example/module/1.0" / directory / "artifact.jar"
            path.parent.mkdir(parents=True)
            path.write_bytes(data)
            return subprocess.run([sys.executable, str(VERIFIER), home], capture_output=True, text=True, timeout=10)

    def assert_valid(self, directory, data):
        result = self.run_fixture(directory, data)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("1 files OK", result.stdout)

    def assert_invalid(self, directory, data, message):
        result = self.run_fixture(directory, data)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn(message, result.stderr)
        self.assertNotIn("files OK", result.stdout)

    def test_padded_hash(self):
        data, digest = payload_with_prefix("0")
        self.assertEqual(len(digest), 40)
        self.assert_valid(digest, data)

    def test_ordinary_full_width_hash(self):
        data, digest = payload_with_prefix("a")
        self.assert_valid(digest, data)

    def test_unpadded_39_character_hash(self):
        data, digest = payload_with_prefix("0")
        short = digest.lstrip("0")
        self.assertEqual(len(short), 39)
        self.assert_valid(short, data)

    def test_multiple_leading_zeros(self):
        data, digest = payload_with_prefix("000")
        short = digest.lstrip("0")
        self.assertEqual(len(short), 37)
        self.assert_valid(short, data)

    def test_corrupted_file_padded_and_unpadded(self):
        data, digest = payload_with_prefix("0")
        for directory in (digest, digest.lstrip("0")):
            with self.subTest(directory=directory):
                self.assert_invalid(directory, data + b"tampered", "Dependency cache checksum mismatch")

    def test_wrong_short_hash_is_not_accepted(self):
        data, digest = payload_with_prefix("a")
        self.assert_invalid(digest[1:], data, "Dependency cache checksum mismatch")

    def test_invalid_directory_names(self):
        for directory in ("g" * 40, "a" * 41, "-abc", "+abc", " abc", "abc ", "0xabc", "ABCDEF", "１２３", "not-a-hash"):
            with self.subTest(directory=directory):
                self.assert_invalid(directory, b"sample", "Unexpected Gradle content-addressed cache path")


if __name__ == "__main__":
    unittest.main(verbosity=2)
