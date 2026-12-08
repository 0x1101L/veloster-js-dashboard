"""Persist Studio output without mixing in its renderer control protocol."""
import contextlib
from datetime import datetime
import os
from pathlib import Path
import sys
import threading


class _Tee:
    def __init__(self, terminal, log, lock, label):
        self.terminal = terminal
        self.log = log
        self.lock = lock
        self.label = label
        self.pending = ""

    def write(self, text):
        with self.lock:
            self.terminal.write(text)
            self.terminal.flush()
            self.pending += text
            while "\n" in self.pending:
                line, self.pending = self.pending.split("\n", 1)
                self._record(line)
        return len(text)

    def _record(self, line):
        timestamp = datetime.now().astimezone().isoformat(timespec="milliseconds")
        self.log.write(f"{timestamp} [{self.label}] {line}\n")
        self.log.flush()

    def flush(self):
        with self.lock:
            self.terminal.flush()
            if self.pending:
                self._record(self.pending)
                self.pending = ""


@contextlib.contextmanager
def session_log(directory):
    directory.mkdir(parents=True, exist_ok=True)
    stamp = datetime.now().strftime("%Y%m%d-%H%M%S-%f")
    path = directory / f"{stamp}-{os.getpid()}.log"
    with path.open("x", encoding="utf-8", buffering=1) as log:
        lock = threading.Lock()
        out = _Tee(sys.stdout, log, lock, "stdout")
        err = _Tee(sys.stderr, log, lock, "stderr")
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            print(f"Studio log: {path}")
            try:
                yield path
            finally:
                out.flush()
                err.flush()


def latest_log(directory):
    paths = sorted(directory.glob("*.log"))
    if not paths:
        raise SystemExit(f"No Studio session logs in {directory}. Start Studio first.")
    return paths[-1]
