"""Verify a signed upgrade on a fresh, owned Ledger_QA emulator."""

import hashlib
import json
from pathlib import Path
import subprocess
import sys

adb = Path(".tools/android-sdk/platform-tools/adb.exe").resolve()
serial = "emulator-5580"
package = "com.ledgerai.personal"
artifacts = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(".tools/release2-hardening")
ownership = json.loads((artifacts / "emulator.json").read_text(encoding="utf-8-sig"))
assert ownership["serial"] == serial and ownership["avd"] == "Ledger_QA"


def call(*args):
    return subprocess.check_output(
        [str(adb), "-s", serial, *map(str, args)], encoding="utf-8", errors="replace"
    )


def run(label, method):
    result = call(
        "shell", "am", "instrument", "-w", "-r", "-e", "class",
        f"com.ledgerai.personal.V6ReleaseUpgradeTest#{method}",
        package + ".test/androidx.test.runner.AndroidJUnitRunner",
    )
    (artifacts / f"{label}.txt").write_text(result, encoding="utf-8")
    print(result[result.find("Time: "):], flush=True)
    assert "OK (1 test)" in result and "FAILURES!!!" not in result


assert call("emu", "avd", "name").splitlines()[0] == "Ledger_QA"
assert call("shell", "getprop", "ro.hardware").strip() in {"ranchu", "goldfish"}
assert "package:" + package not in call("shell", "pm", "list", "packages").splitlines()

baseline = Path("deliverables/ARQ-v0.4.0-rc1/arq. v0.4.0-rc1.apk")
with baseline.open("rb") as source:
    assert hashlib.file_digest(source, "sha256").hexdigest() == (
        "7e9750ecade87e447f26449f7645226a36de5f993ffb2043a7e1bfc789a75634"
    )
print(call("install", baseline.resolve()), flush=True)
print(call("install", "-r", "-t", Path("app/build/outputs/apk/androidTest/release/app-release-androidTest.apk").resolve()), flush=True)
run("upgrade-prepare", "prepareSyntheticBaselineOnPreviousRelease")
print(call("install", "-r", Path("app/build/outputs/apk/release/app-release.apk").resolve()), flush=True)
run("upgrade-verify", "verifyCandidateRetainsEntireSnapshotPreferencesAndModelDirectory")
print("Signed 28 to 29 upgrade preserved the synthetic ledger, settings, model marker and certificate.", flush=True)
