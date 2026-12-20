import json
from pathlib import Path
import tempfile
import unittest
from zipfile import ZipFile

from package_apks import ABIS, collect


class PackagingTest(unittest.TestCase):
    def package(self, root, omit=None, *, variant="nomapNonalyticsFullDebug", release=False):
        outputs = []
        for abi in sorted(ABIS | {"universal"}):
            universal = abi == "universal"
            name = f"{abi}.apk"
            with ZipFile(root / name, "w") as archive:
                for arch in sorted(ABIS if universal else {abi}):
                    for lib in ("one", "two"):
                        if (abi, lib) != omit:
                            archive.writestr(f"lib/{arch}/lib{lib}.so", arch + lib)
            outputs.append({"type": "UNIVERSAL" if universal else "ONE_OF_MANY",
                            "filters": [] if universal else [{"filterType": "ABI", "value": abi}],
                            "outputFile": name, "versionCode": 1, "versionName": "test"})
        (root / "output-metadata.json").write_text(json.dumps({
            "variantName": variant, "elements": outputs}))
        collect(root, root / "dist", release=release)

    def test_release_requires_release_variant(self):
        with tempfile.TemporaryDirectory() as work:
            with self.assertRaisesRegex(ValueError, "unexpected build variant"):
                self.package(Path(work), release=True)
        with tempfile.TemporaryDirectory() as work:
            self.package(Path(work), variant="nomapNonalyticsFullRelease", release=True)

    def test_complete_native_outputs(self):
        with tempfile.TemporaryDirectory() as work:
            self.package(Path(work))
            self.assertEqual(5, len(list((Path(work) / "dist").glob("*.apk"))))

    def test_split_cannot_drop_one_library(self):
        with tempfile.TemporaryDirectory() as work:
            with self.assertRaisesRegex(ValueError, "incomplete native libraries"):
                self.package(Path(work), ("arm64-v8a", "two"))


if __name__ == "__main__":
    unittest.main()
