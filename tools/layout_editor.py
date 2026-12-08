#!/usr/bin/env python3
"""Compatibility entry point for installed versions of Layout Studio."""
import os
from pathlib import Path
import sys

if __name__ == "__main__":
    script = Path(__file__).resolve().parents[1] / "studio/layout_editor.py"
    os.execv(sys.executable, [sys.executable, str(script), *sys.argv[1:]])
