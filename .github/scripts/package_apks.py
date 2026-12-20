"""Validate actual Gradle splits before publishing the AAIdrive+ Android artifacts."""

import argparse
import hashlib
import json
from pathlib import Path
import shutil
from zipfile import ZipFile


ABIS = {"arm64-v8a", "armeabi-v7a", "x86", "x86_64"}


def collect(source, output, *, release=False):
    metadata = json.loads((source / "output-metadata.json").read_text())
    variant = "nomapNonalyticsFullRelease" if release else "nomapNonalyticsFullDebug"
    if metadata["variantName"] != variant:
        raise ValueError("unexpected build variant")
    records = {}
    versions = set()
    native = {}
    for element in metadata["elements"]:
        filters = element["filters"]
        if element["type"] == "UNIVERSAL" and not filters:
            abi = "universal"
        elif len(filters) == 1 and filters[0]["filterType"] == "ABI" and filters[0]["value"] in ABIS:
            abi = filters[0]["value"]
        else:
            raise ValueError(f"unknown output filters: {filters}")
        apk = source / element["outputFile"]
        if apk.parent != source or apk.suffix != ".apk" or abi in records or apk in records.values():
            raise ValueError("invalid or duplicate output")
        with ZipFile(apk) as archive:
            native[abi] = {p: hashlib.sha256(archive.read(p)).digest() for p in archive.namelist()
                           if p.startswith("lib/") and p.endswith(".so")}
        versions.add((element["versionCode"], element["versionName"]))
        records[abi] = apk
    if set(records) != ABIS | {"universal"} or len(versions) != 1:
        raise ValueError("expected one version and all four ABIs plus universal")
    if native["universal"]:
        universal = native["universal"]
        if {path.split("/")[1] for path in universal} != ABIS:
            raise ValueError("unexpected universal ABI coverage")
        for abi in ABIS:
            expected = {p: digest for p, digest in universal.items() if p.startswith(f"lib/{abi}/")}
            if native[abi] != expected:
                raise ValueError(f"incomplete native libraries for {abi}")
    elif any(native.values()):
        raise ValueError("universal APK is missing native libraries")
    else:
        print("No native libraries: ABI-filtered outputs can be byte-identical.")
    output.mkdir(parents=True, exist_ok=True)
    if any(output.iterdir()):
        raise ValueError("use a fresh output directory")
    with (output / "SHA256SUMS").open("w") as checksums:
        for abi, src in sorted(records.items()):
            dest = output / f"AAIdrive-plus-{abi}.apk"
            shutil.copyfile(src, dest)
            digest = hashlib.sha256(dest.read_bytes()).hexdigest()
            print(digest, dest.name, sep="  ", file=checksums)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--release", action="store_true", help="require release outputs; does not sign APKs")
    args = parser.parse_args()
    collect(args.source, args.output, release=args.release)
