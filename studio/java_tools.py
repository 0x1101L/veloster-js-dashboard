"""Locate the JDK for the Java2D host."""
import os
from pathlib import Path
import shutil


def java_tools():
    home = os.environ.get("JAVA_HOME")
    candidates = [Path(home)] if home else []
    candidates += [Path("/opt/homebrew/opt/openjdk@17"), Path("/usr/lib/jvm/java-17-openjdk-amd64")]
    for root in candidates:
        if (root / "bin/java").is_file() and (root / "bin/javac").is_file():
            return str(root / "bin/java"), str(root / "bin/javac")
    java, javac = shutil.which("java"), shutil.which("javac")
    if not java or not javac:
        raise FileNotFoundError("Java/Javac unavailable; set JAVA_HOME to JDK17")
    return java, javac
