#!/usr/bin/env python3
"""Check Gradle's content-addressed dependency cache for corrupted bytes."""
import hashlib
import pathlib
import re
import sys

root = pathlib.Path(sys.argv[1]) / "caches" / "modules-2" / "files-2.1"
count = 0
for path in sorted(root.glob("*/*/*/*/*")):
    if not path.is_file():
        continue
    expected = path.parent.name
    # Gradle 8.9 GroupedAndNamedUniqueFileStore.stripLeadingZeros
    # preserves the legacy unpadded SHA-1 cache-directory representation.
    if not re.fullmatch(r"[a-f0-9]{1,40}", expected):
        raise SystemExit(f"Unexpected Gradle content-addressed cache path: {path}")
    expected = expected.zfill(40)
    with path.open("rb") as stream:
        actual = hashlib.file_digest(stream, "sha1").hexdigest()
    if actual != expected:
        raise SystemExit(f"Dependency cache checksum mismatch: {path}")
    count += 1
print(f"Gradle cache SHA-1 content-address checks: {count} files OK")
