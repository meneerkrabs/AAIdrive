"""Black-box UI and strict instrumentation results on a dedicated, disposable AVD only."""
import json
from pathlib import Path
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

APP = "me.hufman.androidautoidrive"
RUNNER = APP + ".test/androidx.test.runner.AndroidJUnitRunner"
# Explicit inventory: an ignored, renamed or unexecuted test is NOT a pass.
CASES = {'PhoneNavigationContractTest': ['liveMapNeverRequestsConsentWhenOpeningNavigation',
                                 'hereCoordinates',
                                 'osmAndCoordinates',
                                 'openStreetMapPin',
                                 'mapsAddress',
                                 'wazeCoordinates',
                                 'wazeAddress',
                                 'flitsmeisterAddress',
                                 'invalidFlitsmeisterCoordinatesShowErrorWithoutLaunching',
                                 'androidNavigationExtrasAndPopupPolicy'],
 'road.RoadDeviceTest': ['assistantHandsOffOnlyToDestinationField',
                         'permissionPendingSurvivesRecreation',
                         'connectionOffersUsbHelpAndNavigationNeverAutoStarts'],
 'road.RoadPlacesDeviceTest': ['prefillAndRecreationStayIdleAndCancelDoesNotRemember'],
 'road.DriverReturnDeviceTest': ['backFromGeoReviewReturnsToEditedDraftNotOriginalPrefill',
                                 'cancellingHomeEditAfterRecreationRestoresSeparateRouteDraft'],
 'music.MediaJourneyTest': ['driverResumesBeforeTheQueuedPauseReachesThePlayer'],
 'updates.UpdatePromptDeviceTest': ['laterSuppressesSameReleaseAcrossRecreationAndRelaunch',
                                    'connectingDismissesAndDisconnectingDoesNotInterruptAgain',
                                    'connectionDuringHandoffRevokesUpdateNow',
                                    'updateNowRequestsExactlyOneInstall',
                                    'changedAssetRevokesTheVisibleOffer',
                                    'disabledAutomaticUpdatesStayQuiet'],
 'road.RoadAudioDeviceTest': ['checkBothRoutesAndRefreshWithoutPlayback'],
 'road.NavigationHubDeviceTest': ['readyDisplayDoesNotShowWaitingAndDestinationOpensForReview'],
 'LiveMapStatusDeviceTest': ['showsConnectionStateBeforeConsent']}


def plan(api):
    if api not in (29, 34, 35):
        raise ValueError("Unexpected SDK")
    modern = {"road.NavigationHubDeviceTest", "road.RoadAudioDeviceTest", "LiveMapStatusDeviceTest"}
    return {k: v for k, v in CASES.items() if api >= 34 or k not in modern}


def verify(payload, expected):
    started, passed, fields = [], [], {}
    for line in payload.splitlines():
        if line.startswith("INSTRUMENTATION_STATUS: "):
            key, _, value = line[len("INSTRUMENTATION_STATUS: "):].partition("=")
            fields[key] = value
        elif line.startswith("INSTRUMENTATION_STATUS_CODE: "):
            name = fields.get("class", "") + "#" + fields.get("test", "")
            status = int(line.split(": ", 1)[1])
            if status not in (0, 1) or name not in expected:
                raise ValueError(f"Unexpected or unsuccessful case: {name} ({status})")
            if status and len(started) != len(passed):
                raise ValueError("Another case is still open")
            if not status and (len(started) != len(passed) + 1 or started[-1] != name):
                raise ValueError("Result without matching start")
            (started if status else passed).append(name)
            fields = {}
    if (not expected or sorted(started) != sorted(expected) or sorted(passed) != sorted(expected)
            or payload.count("INSTRUMENTATION_CODE:") != 1
            or "FAILURES!!!" in payload or "INSTRUMENTATION_FAILED:" in payload
            or len(re.findall(r"^OK \(", payload, re.M)) != 1
            or not re.search(rf"^OK \({len(expected)} tests?\)\s+INSTRUMENTATION_CODE: -1\s*\Z", payload, re.M)):
        raise ValueError(f"Incomplete or duplicate run: {len(passed)}/{len(expected)}")
    return passed


def dedicated(serial, name, hardware):
    return (bool(re.fullmatch(r"emulator-[0-9]+", serial)) and name == "ci-journey"
            and hardware in ("ranchu", "goldfish"))


class Lab:
    def __init__(self, serial, api):
        self.serial, self.api = serial, api
        if not re.fullmatch(r"emulator-[0-9]+", serial):
            raise ValueError("Not an emulator serial")
        name = self.adb("emu", "avd", "name").splitlines()[0]
        if not dedicated(serial, name, self.shell("getprop", "ro.hardware")):
            raise ValueError("Use a fresh dedicated ci-journey AVD")
        if self.shell("getprop", "ro.build.version.sdk") != str(api):
            raise ValueError("Wrong SDK")
        self.idle()

    def adb(self, *args, timeout=45, binary=False):
        result = subprocess.check_output(["adb", "-s", self.serial, *args], timeout=timeout)
        return result if binary else result.decode().strip()

    def shell(self, *args):
        return self.adb("shell", *args)

    def idle(self):
        if not re.search(r"Media Projection:\s*null", self.shell("dumpsys", "media_projection")):
            raise ValueError("Unexpected screen sharing state")
        if "RoadService" in self.shell("dumpsys", "activity", "services", APP):
            raise ValueError("Guidance unexpectedly active")

    def nodes(self, predicate):
        until = time.monotonic() + 18
        while time.monotonic() < until:
            raw = self.adb("exec-out", "uiautomator", "dump", "/dev/tty", timeout=20)
            if "</hierarchy>" in raw:
                tree = ET.fromstring(raw.split("</hierarchy>")[0] + "</hierarchy>")
                nodes = [n for n in tree.iter("node") if n.get("package") == APP]
                match = next((n for n in nodes if predicate(n)), None)
                if match is not None:
                    return nodes, match
            time.sleep(.25)
        raise TimeoutError("Expected app control was not displayed")

    def tap(self, node):
        x, y, right, bottom = map(int, re.findall(r"-?\d+", node.get("bounds")))
        self.shell("input", "tap", str((x + right) // 2), str((y + bottom) // 2))

    def shot(self, name):
        png = self.adb("exec-out", "screencap", "-p", binary=True)
        if not png.startswith(b"\x89PNG"):
            raise ValueError("No PNG from emulator")
        (self.out / (name + ".png")).write_bytes(png)

    def cold(self):
        self.shell("am", "force-stop", APP)
        self.shell("am", "start", "-W", "-n", APP + "/.phoneui.MainActivity")

    def journey(self):
        # Real taps: no injected first-run preference, direct fragment navigation or granted permissions.
        self.shell("input", "keyevent", "KEYCODE_WAKEUP")
        self.shell("wm", "dismiss-keyguard")
        if self.api >= 33:
            self.shell("cmd", "locale", "set-app-locales", APP, "--user", "0", "--locales", "nl-NL")
        nav = "Navigatie" if self.api >= 33 else "Navigation"
        def resource(node, name):
            return node.get("resource-id") == APP + ":id/" + name
        self.cold()
        for i in range(7):
            _, button = self.nodes(lambda n: resource(n, "btnNext") or n.get("text") == nav)
            if not resource(button, "btnNext"):
                if i < 2:
                    raise ValueError("First-run wizard was skipped")
                break
            self.tap(button)
        else:
            raise ValueError("Wizard did not finish")
        self.shot("welcome-complete")
        self.tap(button)
        _, audio = self.nodes(lambda n: resource(n, "driveAudio"))
        self.tap(audio)
        def refresh(n):
            return n.get("text", "").lower() in ("vernieuwen", "refresh")
        # The Android test also changes the voice preference to prove refresh is not a no-op.
        _, button = self.nodes(refresh)
        self.tap(button)
        rows, _ = self.nodes(refresh)
        text = " ".join(n.get("text", "") for n in rows)
        if not all(k in text for k in ("Spotify:", "Media:", "Navigatiestem:" if self.api >= 33 else "Guidance:")):
            raise ValueError("Audio diagnostics incomplete")
        self.shot("audio")
        self.shell("input", "keyevent", "KEYCODE_BACK")
        _, start = self.nodes(lambda n: resource(n, "openRoad"))
        self.tap(start)
        self.nodes(lambda n: resource(n, "roadTarget"))
        self.idle()
        self.shot("route-idle")
        self.shell("input", "keyevent", "KEYCODE_HOME")
        self.cold()
        self.nodes(lambda n: n.get("text") == nav)
        self.idle()

    def run(self, folder, out):
        suites = plan(self.api)
        self.out = out
        out.mkdir(parents=True, exist_ok=False)
        for apk in ("app.apk", "test.apk"):
            if "Success" not in self.adb("install", "-r", "-t", str(folder / apk), timeout=100):
                raise ValueError(f"Could not install {apk}")
        # Reset only our own debug package on the verified CI emulator, never a phone.
        if "DEBUGGABLE" not in self.shell("dumpsys", "package", APP) or self.shell("pm", "clear", APP) != "Success":
            raise ValueError("Fresh debug installation required")
        report = {"sdk": self.api, "complete": False, "passed": [], "failed": {}}
        def check(label, action):
            print(f"Testing {label}", flush=True)
            try:
                result = action()
                self.idle()
                report["passed"].extend(result or [label])
            except Exception as exc:
                report["failed"][label] = str(exc)[:300]
                print(f"FAILED {label}: {exc}", flush=True)
                self.shot("failure-" + label)
            finally:
                (out / "result.json").write_text(json.dumps(report, indent=2))
                self.shell("am", "force-stop", APP)
        check("onboarding-audio-restart", self.journey)
        for name, methods in suites.items():
            cls = APP + "." + name
            selector = cls + "#" + methods[0] if name == "LiveMapStatusDeviceTest" else cls
            def run_suite():
                log = self.adb("shell", "am", "instrument", "-w", "-r", "-e", "updatePromptLab", "yes",
                               "-e", "class", selector, RUNNER, timeout=160)
                (out / (name + ".txt")).write_text(log)
                return verify(log, {cls + "#" + method for method in methods})
            check(name, run_suite)
        report["complete"] = True
        (out / "result.json").write_text(json.dumps(report, indent=2))
        print(f"API {self.api}: {len(report['passed'])} passed, failed groups: {list(report['failed'])}")
        if report["failed"]:
            raise SystemExit(1)


if __name__ == "__main__":
    Lab(sys.argv[1], int(sys.argv[2])).run(Path(sys.argv[3]), Path(sys.argv[4]))
