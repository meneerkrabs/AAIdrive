"""Run the opt-in JVM-to-Android RHMI check against a dedicated emulator."""

import argparse
import os
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET


PACKAGE = "io.bimmergestalt.headunit"
TASK = "testNomapNonalyticsFullDebugUnitTest"
TEST = "me.hufman.androidautoidrive.notifications.HeadunitNavigationTest"


def run(serial, output):
    if not re.fullmatch(r"emulator-[0-9]+", serial):
        raise ValueError("a dedicated Android emulator is required")

    def adb(*args, binary=False, timeout=15):
        return subprocess.check_output(["adb", "-s", serial, *args], text=not binary, timeout=timeout)

    def snapshot(name):
        (output / name).write_bytes(adb("exec-out", "screencap", "-p", binary=True))

    output.mkdir(parents=True, exist_ok=True)
    if "package:" not in adb("shell", "pm", "path", PACKAGE):
        raise RuntimeError("install Simulator-kt first")
    adb("shell", "am", "force-stop", PACKAGE)
    forwarded = False
    try:
        # A cold Compose launch on the software-rendered CI emulator can exceed 15 s.
        launch = adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.MainActivity", timeout=90)
        if "Status: ok" not in launch.splitlines():
            raise RuntimeError(f"Simulator failed to launch: {launch.strip()}")
        print(launch.strip(), flush=True)
        adb("forward", "--no-rebind", "tcp:14006", "tcp:4006")
        forwarded = True
        command = ["./gradlew", "--max-workers=2", "-PdriveSimulator=true", ":app:" + TASK,
                   "--tests", TEST, "--rerun"]
        with subprocess.Popen(command, env={**os.environ, "CI": "false"}) as job:
            clicked = False
            deadline = time.monotonic() + 480
            try:
                while job.poll() is None and not clicked and time.monotonic() < deadline:
                    raw = adb("exec-out", "uiautomator", "dump", "/dev/tty")
                    if "</hierarchy>" not in raw or "<?xml" not in raw:
                        time.sleep(1)
                        continue
                    ui = ET.fromstring(raw[raw.index("<?xml"):raw.index("</hierarchy>")+12])
                    nodes = [node for node in ui.iter("node") if node.get("package") == PACKAGE]
                    text = " ".join(node.get("text", "") for node in nodes)
                    if not all(token in text for token in ("300 m", "Rechtsaf naar de teststraat", "ETA 12:45")):
                        time.sleep(1)
                        continue
                    row = next(node for node in nodes if "300 m" in node.get("text", ""))
                    left, top, right, bottom = map(int, re.findall(r"[0-9]+", row.attrib["bounds"]))
                    snapshot("list.png")
                    adb("shell", "input", "tap", str((left+right)//2), str((top+bottom)//2))
                    clicked = True
                    for _ in range(5):
                        details = adb("exec-out", "uiautomator", "dump", "/dev/tty")
                        if PACKAGE in details and all(s in details for s in (
                            "AAIdrive · simulatie", "300 m", "Rechtsaf naar de teststraat", "ETA 12:45"
                        )):
                            snapshot("details.png")
                            break
                    else:
                        raise RuntimeError("could not read back the details screen")
                if job.wait(timeout=120) or not clicked:
                    raise RuntimeError("the simulator did not complete the list-to-details interaction")
            finally:
                if job.poll() is None:
                    job.terminate()
    finally:
        try:
            if forwarded:
                adb("forward", "--remove", "tcp:14006")
        finally:
            adb("shell", "am", "force-stop", PACKAGE)
    report = Path("app/build/test-results") / TASK / ("TEST-" + TEST + ".xml")
    cases = list(ET.parse(report).iter("testcase"))
    if len(cases) != 1 or any(cases[0].find(k) is not None for k in ("skipped", "failure", "error")):
        raise RuntimeError("expected one passed simulator test")
    print("Simulator-kt: instruction, distance, ETA and returned details focus verified")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("serial")
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    run(args.serial, args.output)