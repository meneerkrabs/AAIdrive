"""Fail if the instrumentation runner succeeded without exercising the contracts."""

from pathlib import Path
import sys
import xml.etree.ElementTree as ET

expected = {"mapsAddress", "wazeCoordinates", "wazeAddress", "flitsmeisterAddress",
            "androidNavigationExtrasAndPopupPolicy", "hereCoordinates", "osmAndCoordinates",
            "openStreetMapPin", "liveMapNeverRequestsConsentWhenOpeningNavigation",
            "invalidFlitsmeisterCoordinatesShowErrorWithoutLaunching"}
passed = set()
for report in Path(sys.argv[1]).rglob("TEST-*.xml"):
    for test in ET.parse(report).iter("testcase"):
        if test.get("classname") != "me.hufman.androidautoidrive.PhoneNavigationContractTest":
            continue
        if any(test.find(key) is not None for key in ("failure", "error", "skipped")):
            raise SystemExit(f"Contract did not pass: {test.get('name')}")
        passed.add(test.get("name"))
if expected - passed:
    raise SystemExit(f"Missing Android contract tests: {sorted(expected - passed)}")
print("Passed on device:", sorted(passed))
