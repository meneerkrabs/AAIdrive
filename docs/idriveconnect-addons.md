# IDriveConnectAddons with AAIdrive+

Install AAIdrive+ **first**. The five [BimmerGestalt add-ons](https://github.com/BimmerGestalt/IDriveConnectAddons/releases/tag/latest_build) are optional, separate apps. Pick only what you need, then return to **Addons** on the phone to refresh the list. You do not need to grant personal data access to use the four gauges. Do not configure apps or start screen sharing while driving.

| Add-on | Verified with the published add-on APK | Not established |
| --- | --- | --- |
| CDS Gauges | Launched from Addons; all four phone gauges reacted to two simulated samples in the debug test. | Actual sensor availability on a specific car. |
| CDS Details | Opened the list of car data channels. | Which channels the vehicle populates, including DPF data. |
| AndrOBD BimmerGestalt | Opened its connection screen. | Recording in a separate AndrOBD installation. |
| Bimmer Scrobbler | Opened its setup screen. | Delivery to a scrobbler or Last.fm. |
| Screen Mirroring | Opened the Android 15 sharing prompt with a single-app option. Cancelling left no projection active. | Video on an actual head unit, Waze or Flitsmeister projection, and remote input. |

The main app does not bundle these APKs. [Hass Gestalt](https://github.com/BimmerGestalt/HassGestalt) and [ReadYou Gestalt](https://github.com/BimmerGestalt/ReadYou) are separate projects, not part of this test. The add-on repository’s future ideas are not shipped features.

## Why the indicators differ

A direct connection service can receive data from the vehicle independently of Android’s Car Data Service (CDS) permissions. It does not imply a live connection or permission to record the screen. The Addons page now shows the direct connection separately from the CDS permissions requested by the installed APK and granted by Android. The published AAIdrive+ 1.5.1 build still showed both CDS checks as enabled for a direct service.

If the meters stay at zero after you remove the host and change signing keys, check the standard data indicator. On the test emulator the installed add-ons lost `CDS_normal` when the signed host was replaced by a debug build. Reinstalling the **same trusted add-on APK over itself**, without deleting its data, restored the permission. Reopen Addons to refresh it. Do not uninstall the host or enable personal data just to troubleshoot a gauge.

## Reproduce on a disposable Android 15 Google Play emulator

The launch check used the [1.5.1 ARM64 release](https://github.com/meneerkrabs/AAIdrive/releases/tag/1.5.1) and the [five separate release assets](https://github.com/BimmerGestalt/IDriveConnectAddons/releases/tag/latest_build) at [270032d](https://github.com/BimmerGestalt/IDriveConnectAddons/tree/270032dac044140aafd59ad91723040bd326b232). The tag can move. The data test uses a debug host and the unmodified add-on APKs, not an actual vehicle. No personal account, location, VIN, real notifications, or screen-sharing consent is needed.

Use a clean, unlocked `sdk_gphone` emulator with no other apps or accounts. Follow the [build prerequisites](../README.md#build-locally). Set `ANDROID_SERIAL` to **only** the disposable emulator, and `ADDONS` to a directory containing the five verified upstream release APKs. Install the debug host on the clean emulator, **not over a production app**. The optional tests are not part of the navigation CI job.

```sh
set -eu
case "${ANDROID_SERIAL:?set the disposable emulator serial}" in emulator-*) ;; *) exit 1 ;; esac
test "$(adb -s "$ANDROID_SERIAL" shell getprop ro.kernel.qemu | tr -d '\r')" = 1
export AndroidAutoIdrive_SpotifyApiKey=unset
CI=false ./gradlew -PdriveDeviceTests=true :app:assembleNomapNonalyticsFullDebug \
    :app:assembleNomapNonalyticsFullDebugAndroidTest
out=app/build/outputs/apk
adb -s "$ANDROID_SERIAL" install -t "$out"/nomapNonalyticsFull/debug/*-debug.apk
adb -s "$ANDROID_SERIAL" install -t "$out"/androidTest/nomapNonalyticsFull/debug/*-debug-androidTest.apk
for name in androbd_gestalt bimmerscrobbler cds_details cds_gauges screen_mirror; do
    adb -s "$ANDROID_SERIAL" install "${ADDONS:?}/$name-release.apk"
done
adb -s "$ANDROID_SERIAL" shell am instrument -w -e driveAddons true \
    -e class me.hufman.androidautoidrive.ConnectedAddonsTest \
    me.hufman.androidautoidrive.test/androidx.test.runner.AndroidJUnitRunner
```

Require `OK (3 tests)` and compare both captures. The automated checks cover discovery, permission reporting, CDS updates by name and numeric ID, and the foreground gauge app. They do **not** read numbers from its canvas. Retrieve the two images from the debug host and inspect them:

```sh
for speed in 36 72; do
    adb -s "$ANDROID_SERIAL" exec-out run-as me.hufman.androidautoidrive \
        cat "files/gauges-$speed.png" > "gauges-$speed.png"
done
```

| Capture | Speed | Torque | Engine | Oil |
| --- | ---: | ---: | ---: | ---: |
| `gauges-36.png` | 36 km/h | 90 Nm | 62 °C | 70 °C |
| `gauges-72.png` | 72 km/h | 230 Nm | 91 °C | 103 °C |

The upper needles can cover digits. Check that the needles and the temperature readings both move. These are test inputs, not a road test.
