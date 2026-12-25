#!/usr/bin/env python3
"""Run synthetic host tests without Android, private logs, network or ADB."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

from build import checked_js_api_jar

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tests"))
from theme_fixtures import fixture_assets


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java", default="java")
    parser.add_argument("--js-api-jar", type=Path)
    args = parser.parse_args()
    js_api = checked_js_api_jar(args.js_api_jar)
    found = shutil.which(args.java)
    if not found:
        raise SystemExit("A compatible JDK java is required")
    java = Path(found).resolve()
    javac = java.with_name("javac.exe" if os.name == "nt" else "javac")
    hub = ROOT / "hub/src/com/veloster/carplayhub"
    sources = [ROOT / "app/src/main/java/com/veloster/dashboard/vehicle/Telemetry.java",
               ROOT / "app/src/main/java/com/veloster/dashboard/vehicle/pd/PdTelemetryDecoder.java",
               ROOT / "app/src/main/java/com/veloster/dashboard/vehicle/jsn/JsnTelemetryDecoder.java",
               ROOT / "app/src/main/java/com/veloster/dashboard/vehicle/pd/PdPowertrain.java",
               ROOT / "app/src/main/java/com/veloster/dashboard/vehicle/pd/PdGearState.java",
               *[ROOT / "app/src/main/java/com/veloster/dashboard/vehicle/js" / (name + ".java") for name in ("JsPowertrain", "JsGearState", "JsTelemetryDecoder")],
               ROOT / "app/src/main/java/com/veloster/dashboard/vehicle/ShiftGuide.java",
               ROOT / "engine/theme/src/com/veloster/dashboard/theme/ThemeSpec.java",
               ROOT / "engine/theme/src/com/veloster/dashboard/theme/ThemeTextMetrics.java",
               ROOT / "app/src/0x1101L/java/com/veloster/dashboard/theme/ThemeCatalog.java",
               ROOT / "app/src/0x1101L/java/com/veloster/dashboard/theme/ThemeRepository.java",
               ROOT / "engine/theme/src/com/veloster/dashboard/theme/ThemeJsonParser.java",
               ROOT / "engine/theme/src/com/veloster/dashboard/theme/ThemePalette.java",
               ROOT / "app/src/0x1101L/java/com/veloster/dashboard/theme/ThemeSelectionDraft.java",
               ROOT / "app/src/0x1101L/java/com/veloster/dashboard/theme/ThemeResources.java",
               ROOT / "app/src/0x1101L/java/com/veloster/dashboard/view/overview/ThemeLayout.java",
               ROOT / "app/src/main/java/com/veloster/dashboard/view/overview/OverviewLayout.java",
               ROOT / "shared/src/com/veloster/i18n/UiText.java",
               ROOT / "app/src/main/java/com/veloster/dashboard/vehicle/HscanFrameDecoder.java",
               ROOT / "app/src/main/java/com/veloster/dashboard/vehicle/HscanProfile.java"]
    sources += [hub / (name + ".java") for name in ("RadioTrial", "BluetoothSession", "RebootRequest", "QuickEntryPolicy", "EngineerWifiControl")]
    tests = sorted((ROOT / "tests").glob("*Test.java"))
    sources += [ROOT / "app/src/0x1101L/java/com/veloster/dashboard/debugger/HudEventLog.java", ROOT / "app/src/0x1101L/java/com/veloster/dashboard/debugger/JsSessionLog.java", ROOT / "shared/src/com/veloster/diagnostics/ErrorLog.java", ROOT / "app/src/main/java/com/veloster/dashboard/view/DashboardPage.java", ROOT / "app/src/0x1101L/java/com/veloster/dashboard/debugger/JsDiagState.java"]
    sources += [ROOT / "app/src/0x1101L/java/com/veloster/dashboard/debugger/JsLogger.java",
                ROOT / "tests/java_stubs/android/util/Log.java", ROOT / "studio/java_stubs/android/content/Context.java",
                ROOT / "studio/java_stubs/android/content/res/AssetManager.java", ROOT / "tests/java_stubs/android/graphics/Bitmap.java",
                ROOT / "tests/java_stubs/android/graphics/BitmapFactory.java", ROOT / "tests/java_stubs/android/graphics/Typeface.java",
                ROOT / "tests/JsLoggerTest.java"]
    sources += tests
    (ROOT / "build").mkdir(exist_ok=True)
    if js_api:
        vehicle = ROOT / "app/src/main/java/com/veloster/dashboard/vehicle"
        sources += [vehicle / "VehicleSource.java",
                    ROOT / "integration/js-api/src/com/veloster/dashboard/vehicle/JsApiTelemetryBridge.java"]
        bridge_test = ROOT / "integration/js-api/test/JsApiBridgeTest.java"
        sources.append(bridge_test)
        tests.append(bridge_test)
    with tempfile.TemporaryDirectory(prefix="vn-public-tests-", dir=ROOT / "build") as temporary:
        classpath = os.pathsep.join((temporary, str(js_api))) if js_api else temporary
        subprocess.run([str(javac), "-encoding", "UTF-8", "-d", temporary, "-classpath", classpath,
                        *map(str, sources)], check=True)
        for test in tests:
            cls = ("com.veloster.dashboard.vehicle." if test.stem in ("HscanFrameDecoderTest", "JsApiBridgeTest") else
                   "com.veloster.carplayhub." if test.stem == "EngineerWifiControlTest" else
                   "com.veloster.dashboard.theme." if test.stem in ("ThemeResourcesTest", "TextStyleInheritanceTest") else "") + test.stem
            command=[str(java), "-ea", "-Ddashboard.test.themes=" + str(fixture_assets() / "themes"), "-cp", classpath, cls]
            if test.stem=="ThemeManifestTest":
                command += [str(fixture_assets() / "themes"), str(ROOT / "themes/assets/themes")]
            subprocess.run(command, check=True)
    print("PASS: " + str(len(tests)) + " synthetic host test programs. Vehicle operation is outside this scope.")


if __name__ == "__main__":
    main()
