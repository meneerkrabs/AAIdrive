import unittest
import journeys as j


class DeviceGate(unittest.TestCase):
    name = "lab.Example#driver"

    def result(self, code=0):
        fields = "INSTRUMENTATION_STATUS: class=lab.Example\nINSTRUMENTATION_STATUS: test=driver\n"
        return (fields + "INSTRUMENTATION_STATUS_CODE: 1\n" + fields +
                f"INSTRUMENTATION_STATUS_CODE: {code}\nOK (1 test)\nINSTRUMENTATION_CODE: -1")

    def test_complete_result(self):
        self.assertEqual([self.name], j.verify(self.result(), {self.name}))

    def test_fail_closed(self):
        bad = [self.result(code) for code in [-1, -2, -3, -4]]
        bad += ["OK (0 tests)", self.result().replace("driver", "other"), self.result() * 2,
                self.result().split("OK")[0], self.result().replace("OK (1 test)", "FAILURES!!!")]
        for payload in bad:
            with self.subTest(payload=payload), self.assertRaises(ValueError):
                j.verify(payload, {self.name})
        with self.assertRaises(ValueError):
            j.verify(self.result(), {self.name, "lab.Example#second"})

    def test_corrupt_reports(self):
        good = self.result()
        for bad in [good.replace("CODE: 1", "CODE: 7").replace("CODE: 0", "CODE: 1").replace("CODE: 7", "CODE: 0"),
                    "FAILURES!!!\n" + good, good + "\nINSTRUMENTATION_CODE: -1",
                    "OK (1 test)\n" + good, good.replace("OK (1 test)", "OK (1 test)\ncrashed")]:
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                j.verify(bad, {self.name})

    def test_device_boundaries(self):
        for serial, name, hardware in [("123", "ci-journey", "ranchu"),
                                       ("emulator-5554", "personal", "ranchu"),
                                       ("emulator-5554", "ci-journey", "phone")]:
            self.assertFalse(j.dedicated(serial, name, hardware))
        self.assertTrue(j.dedicated("emulator-5554", "ci-journey", "ranchu"))

    def test_plan_requires_matching_android(self):
        self.assertNotIn("LiveMapStatusDeviceTest", j.plan(29))
        for api in [29, 34, 35]:
            self.assertIn("music.MediaJourneyTest", j.plan(api))
            self.assertIn("updates.UpdatePromptDeviceTest", j.plan(api))
        self.assertIn("road.NavigationHubDeviceTest", j.plan(34))
        with self.assertRaises(ValueError):
            j.plan(0)


if __name__ == "__main__":
    unittest.main()
