"""Follow the app's log once instead of re-reading Android's whole log for every check.

Each check used to re-read the log, about 3 seconds a time on an emulator. This keeps one filtered `logcat`
running into an append-only file, so checks are quick and positions never move. It cannot recover a line that
Android never stored; for that see `on_screen` in visual-evidence.py.
"""
import pathlib
import subprocess
import tempfile
import time

SYNC = "WriggleHarness"


class LiveLog:
    def __init__(self, *tags):
        self.path = pathlib.Path(tempfile.mkdtemp(prefix="wriggle-log-")) / "app.log"
        self.args = ["adb", "logcat", "-v", "brief", "-s", *tags, SYNC + ":I", "*:S"]
        self.count = 0
        self.start = 0
        self.proc = None
        self._open()
        self.sync()

    def _open(self):
        self.file = open(self.path, "ab", buffering=0)
        self.proc = subprocess.Popen(self.args, stdout=self.file, stderr=subprocess.STDOUT)

    def _all(self):
        return self.path.read_text(errors="replace")

    def read(self):
        if self.proc.poll() is not None:
            raise RuntimeError("logcat stream ended: evidence would be incomplete")
        return "\n".join(l for l in self._all()[self.start:].split("\n") if SYNC not in l)

    def sync(self, timeout=30):
        """Return once everything logged before this call has arrived."""
        self.count += 1
        token = "sync-%d-end" % self.count
        subprocess.run(["adb", "shell", "log", "-p", "i", "-t", SYNC, token], check=True, timeout=timeout)
        until = time.monotonic() + timeout
        while token not in self._all()[-20000:]:
            if time.monotonic() > until or self.proc.poll() is not None:
                raise RuntimeError("logcat stream did not deliver " + token)
            time.sleep(0.02)

    def mark(self):
        self.sync()
        return len(self.read().splitlines())

    def reset(self):
        self.sync()
        self.start = len(self._all())

    def close(self):
        self.proc.terminate()
