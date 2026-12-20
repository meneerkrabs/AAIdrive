# Live map on the central MINI / BMW display

There are two mutually exclusive ways to use this display. For the built-in route with spoken guidance and the phone screen off, see [AAIdrive navigation](road-navigation.md). The rest of this page describes **sharing another app** only.

**What is shared:** the Android app window the phone user selects. The car shows its pixels in a separate read-only AAIdrive menu entry. The phone owns the map, position, route, reroutes, speech and traffic. AAIdrive does not start a second route, replace the factory map, populate the instrument cluster or HUD, or send controller input to the phone. No map SDK or external screen-mirroring add-on is needed. JPEG frames travel over the existing local car connection, up to four frames per second before transport limits. They are not written to storage or uploaded by this feature.

## Setup while parked

1. Use a phone with Android single-app sharing (Android 14 QPR2 or newer on supported builds). Connect to a compatible MINI/BMW RHMI head unit. Check for **Live map** (**Livekaart**) under Navigation or Connected Apps. Availability depends on the head unit. Existing vehicle restrictions remain in effect.
2. Start the intended route in your preferred navigation app. In AAIdrive, **Navigation** also offers Google Maps, Waze, Flitsmeister, HERE WeGo, OsmAnd and OpenStreetMap web. Verify the destination on the phone. A search or a map pin is not a started route. OsmAnd can require offline maps. The OpenStreetMap website is not a turn-by-turn navigation app.
3. In AAIdrive choose **Navigation → Share map with iDrive**. Read the warning, then in Android choose **A single app** and the navigation app. **Cancel if the single-app choice is unavailable. Never select the entire display.** Android owns this choice; the public API does not tell AAIdrive which app or sharing mode you selected. Sharing the whole screen could show private notifications or other apps to passengers.
4. Open **Live map** in the car. Keep the navigation app visible, the phone unlocked and powered. Landscape fills more of the car display. Portrait is fitted without cropping the next turn or ETA. Do not interact with the phone while driving. Respect local rules. If the picture lags or freezes, rely on the phone’s audio, not the image.
5. Stop via Android’s sharing indicator, the service notification, or AAIdrive. Hiding the selected window clears the view. Locking, stopping or disconnecting ends sharing. A new session requires new consent. Some apps, sensitive content and device policies may block sharing.

## When the car still shows the setup card

While parked, check the two status lines in **Navigation**. Opening this page never starts capture.

- **Car**: open Live map in the car. The phone should change from “Car connected” to “Live map is ready for images” even before sharing. The setup card can be drawn without focus. If the phone keeps asking you to open Live map, leave and re-enter the car menu. A send error is reported separately. Ready means the app can attempt a write, not proof the display painted it.
- **Android**: the Stop button only means a sharing session exists. The second line distinguishes missing visibility confirmation, a hidden app, waiting for the first image, receiving frames, and pausing after receiving frames. Returning to AAIdrive can hide the selected app. If Android only offers the entire display, cancel and use built-in navigation instead.

## Destination links

The HERE WeGo button uses a [driving route link](https://docs.here.com/wego-pro/docs/share-route-dl) for coordinates and a geographical search for text. [OsmAnd](https://osmand.net/docs/technical/algorithms/osmand-intents) handles OSM-based offline navigation. An OpenStreetMap marker/search can also be opened separately on the web. Android share links with explicit destinations can be imported, but a camera position is not a destination. Android intent tests check the handoff contract, not acceptance by every version of every provider.

## Opt-in verification on two disposable emulators

To isolate the car connection without starting Android sharing, use the same emulator pair and ports below with `-e class me.hufman.androidautoidrive.LiveMapStatusDeviceTest -e liveMapCards yes`. Check the status on the phone and compare the idle, A, B and cleared frames on Simulator-kt. These are synthetic test cards, not navigation or screen capture.

The `LiveMapEmulatorTest` is not a headless CI success claim. Install the debug app and its `-PdriveDeviceTests=true` instrumented tests on a Google Play AVD, and Simulator-kt on a separate landscape AVD. Use only a test route. Run `adb -s <head-unit> forward --no-rebind tcp:14006 tcp:4006` and `adb -s <phone> reverse --no-rebind tcp:14006 tcp:14006`. Start Simulator-kt, then run:

```sh
adb -s <phone> shell am instrument -w -e class me.hufman.androidautoidrive.LiveMapEmulatorTest -e liveMapLab yes me.hufman.androidautoidrive.test/androidx.test.runner.AndroidJUnitRunner
```

The simulator entry is opened by the test and uses test-only connection and certificate fixtures. The system consent flow, frame conversion, JPEG renderer, Etch connection and virtual head unit are real. Explicitly choose a single app and Maps in the phone prompt. Compare both displays while changing the emulator location. Check the idle view after hiding the selected window, then stop from Android. Remove the named forward and reverse. A real MINI is still needed for display availability and latency checks.
