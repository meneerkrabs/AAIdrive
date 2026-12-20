# What the emulator tests prove

These are separate checks. The head-unit test does **not** replay a live provider session, and none of these checks runs MINI firmware. Use a disposable emulator without personal accounts.

| Check | Input and observation | Not covered |
| --- | --- | --- |
| `PhoneNavigationContractTest` | The AAIdrive Navigation page sends explicit Android VIEW intents for Google Maps, Waze and Flitsmeister. Espresso captures and asserts the destination and package. Android notification fixtures check guidance parsing, the app allowlist and suppression of repeated popups. | No third-party apps, networks, account or vehicle required. The notifications are constructed by the test. |
| `HeadunitNavigationTest` | The AAIdrive JVM test client sends a synthetic instruction through the notification views and a loopback Etch connection. Simulator-kt renders the list. UI Automator locates the actual row by distance, instruction and ETA. A tap must open the details screen, send a focus event back and display the same instruction. | The phone resources and security service are test doubles. No production authorization, vehicle bus, physical rotary knob, or firmware-specific graphics are tested. |
| Optional real-provider test | A human-approved installation and simulated GPS can check that the receiving app opens a route and, after onboarding, emits usable directions. | Do not assume one version, route or locale proves another. No provider binaries are bundled, redistributed or installed by CI. |

## Run the Android checks

Use the [normal build prerequisites](../README.md#build-locally), JDK 17, an Android 9+ emulator, and a single target. The workflow uses Android 10 x86 and Android 15 x86_64. `driveDeviceTests` selects the standard AndroidX runner for these tests rather than the legacy DEX-rewriting runner. Neither the runner nor the simulator is included in the downloadable app.

```sh
export AndroidAutoIdrive_SpotifyApiKey=unset
CI=false ./gradlew -PdriveDeviceTests=true :app:connectedNomapNonalyticsFullDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=me.hufman.androidautoidrive.PhoneNavigationContractTest
python3 .github/scripts/verify_device_tests.py app/build/outputs/androidTest-results/connected
```

## Run the virtual iDrive check

The API 35 job uses [BimmerGestalt/Simulator-kt at the tested revision](https://github.com/BimmerGestalt/Simulator-kt/tree/698402015105fe74fe819502a5eae47d31b23954). The simulator is a separate Android app. Run it only on a disposable, isolated emulator: the simulator server accepts connections without production authentication. The test driver uses an ADB forward from local port 14006 to port 4006, closes it and stops the simulator after the test. No vehicle, connected phone or personal notification feed is needed.

```sh
# Use a fresh build/headunit directory. Substitute your dedicated emulator serial.
export AndroidAutoIdrive_SpotifyApiKey=unset
export ANDROID_SERIAL=emulator-5554
git clone https://github.com/BimmerGestalt/Simulator-kt.git build/headunit
git -C build/headunit checkout --detach 698402015105fe74fe819502a5eae47d31b23954
(cd build/headunit && ./gradlew :app:assembleDebug)
adb -s "$ANDROID_SERIAL" install build/headunit/app/build/outputs/apk/debug/app-debug.apk
adb -s "$ANDROID_SERIAL" shell wm density 300
adb -s "$ANDROID_SERIAL" shell wm user-rotation lock 1
python3 .github/scripts/simulator_test.py "$ANDROID_SERIAL" build/drive-evidence
```

Inspect `list.png` and `details.png` in `build/drive-evidence` or the Android 15 artifact. This tests the notification list, **not** a mirrored map or projection of another app.

## Real-provider smoke test, outside CI

Tested from the fork at `c81b569` on a disposable Android 15 ARM64 emulator. Entered `52.0907,5.1214` on the Navigation page, with the emulator GPS near `52.076,5.092`. These are public test coordinates in Utrecht, not a user route.

- **Flitsmeister 10.38:** the AAIdrive button opened its route screen. With simulated GPS, the destination matched and Flitsmeister displayed a 4 km, 12 minute route. The next steps required onboarding and acceptance of terms. No live guidance notification was captured.
- **Waze 4.100.1.0:** Android reported an incoming navigation intent from AAIdrive with the expected coordinates. Waze reached its terms screen; route calculation was not verified.
- **Google Maps:** only the Android contract was tested, not a live Maps installation.

For a full follow-up, complete onboarding yourself and grant notification access on the isolated device. Compare the actual navigation notification at two simulated GPS points to the visible iDrive guidance, then stop navigation and verify the row disappears. Test the final vehicle-specific behavior while parked.
