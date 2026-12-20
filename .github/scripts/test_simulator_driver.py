"""Exercise the startup boundary without a device; the full flow runs on API 35."""

from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

from simulator_test import PACKAGE, run


class SimulatorStartupTest(unittest.TestCase):
    def start(self, response):
        calls = []

        def device(command, *, timeout, text):
            args = command[3:]
            calls.append(args)
            if args[:3] == ["shell", "pm", "path"]:
                return "package:/data/app/base.apk"
            if args[:3] == ["shell", "am", "start"]:
                if timeout < 25:
                    raise subprocess.TimeoutExpired(command, timeout)
                return response
            if args[:2] == ["forward", "--no-rebind"]:
                raise RuntimeError("forward already in use")
            return "" if text else b""

        with tempfile.TemporaryDirectory() as output, patch("simulator_test.subprocess.check_output", device):
            with self.assertRaises(RuntimeError) as error:
                run("emulator-5554", Path(output))
        self.assertEqual(calls[-1], ["shell", "am", "force-stop", PACKAGE])
        self.assertNotIn(["forward", "--remove", "tcp:14006"], calls)
        return str(error.exception), calls

    def test_slow_cold_start_does_not_remove_another_forward(self):
        error, _ = self.start("Status: ok\nWaitTime: 25000\nComplete\n")
        self.assertEqual(error, "forward already in use")

    def test_android_reported_timeout_does_not_start_the_test(self):
        error, calls = self.start("Status: timeout\nComplete\n")
        self.assertIn("Status: timeout", error)
        self.assertFalse(any(args[0] == "forward" for args in calls))


if __name__ == "__main__":
    unittest.main()
