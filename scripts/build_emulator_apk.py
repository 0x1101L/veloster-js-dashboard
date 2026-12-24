#!/usr/bin/env python3
"""Build an Android emulator APK with made-up data. It is not for a vehicle and has its own package name."""
import argparse
from datetime import datetime, timedelta, timezone
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = "com.veloster.dashboard.emulator"
APP = "app/src/main/java/com/veloster/dashboard/"
# (file, text in the vehicle source, text in the emulator copy)
CHANGES = (
    ("app/AndroidManifest.xml", 'package="com.veloster.dashboard"', 'package="' + PACKAGE + '"'),
    # Current emulators refuse apps that target older releases; 28 still runs with the same look.
    ("app/AndroidManifest.xml", 'android:targetSdkVersion="17"', 'android:targetSdkVersion="28"'),
    ("app/AndroidManifest.xml", '<uses-library android:name="automotive" android:required="true" />', ""),
    ("app/AndroidManifest.xml", 'android:label="@string/app_name"', 'android:label="Dashboard (emulator)"'),
    (APP + "vehicle/HscanDataClient.java",
     "return HscanProfile.identify(android.os.Build.PRODUCT,android.os.Build.VERSION.INCREMENTAL);",
     "return HscanProfile.Kind.JS;"),
    (APP + "DashboardActivity.java", "DashboardView.attachStandalone(this,new MediaState(),true)",
     "DashboardView.attachStandalone(this,VehicleDataClient.MEDIA,true)"),
    (APP + "DashboardActivity.java", "        LanguageSettings.init(this);\n        requestWindowFeature",
     "        VehicleDataClient.firstRun(this);\n        LanguageSettings.init(this);\n        requestWindowFeature"),
)


def prepare(tree):
    """Copies the sources to tree and applies the emulator changes there; the repository is not modified."""
    skip = shutil.ignore_patterns("__pycache__", ".DS_Store")
    for name in ("app", "compile-stubs", "engine", "screens", "scripts", "shared", "themes", "translations"):
        shutil.copytree(ROOT / name, tree / name, ignore=skip)
    for name, old, new in CHANGES:
        path = tree / name
        text = path.read_text(encoding="utf-8")
        if text.count(old) != 1:
            raise SystemExit("Emulator change no longer matches " + name + ": " + old)
        path.write_text(text.replace(old, new), encoding="utf-8")
    shutil.copy(ROOT / "tools/emulator/VehicleDataClient.java", tree / APP / "vehicle/VehicleDataClient.java")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java", required=True, type=Path, help="Compatible JDK java executable")
    parser.add_argument("--android-jar", required=True, type=Path)
    parser.add_argument("--build-tools", required=True, type=Path)
    parser.add_argument("--keystore", type=Path, default=Path.home() / ".android/debug.keystore")
    args = parser.parse_args()
    java, tools = args.java.resolve(), args.build_tools.resolve()
    stamp = datetime.now(timezone(timedelta(hours=9))).strftime("%Y%m%d-%H%M%S")
    work = ROOT / "build" / ("emulator-" + stamp)
    tree, out, target = work / "source", work / "out", work / ("JS-Dashboard-emulator-" + stamp + ".apk")
    work.mkdir(parents=True)
    prepare(tree)
    env = dict(os.environ, JAVA_HOME=str(java.parents[1]))

    def run(*command):
        subprocess.run([str(part) for part in command], env=env, check=True)

    run(sys.executable, tree / "scripts/build.py", "dashboard", "--java", java,
        "--android-jar", args.android_jar.resolve(), "--aapt2", tools / "aapt2",
        "--r8-jar", tools / "lib/d8.jar", "--out", out)
    run(tools / "zipalign", "-f", "4", out / "dashboard-UNSIGNED.apk", out / "aligned.apk")
    run(tools / "apksigner", "sign", "--ks", args.keystore, "--ks-pass", "pass:android",
        "--v1-signing-enabled", "true", "--v2-signing-enabled", "true", "--v4-signing-enabled", "false",
        "--out", target, out / "aligned.apk")
    run(tools / "apksigner", "verify", target)
    shutil.rmtree(tree)
    print(f"{hashlib.sha256(target.read_bytes()).hexdigest()}  {target}")


if __name__ == "__main__":
    main()
