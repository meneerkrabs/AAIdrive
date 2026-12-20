# AAIdrive navigation (development build)

While parked, open **Navigation → Navigate with AAIdrive**. Type an address or `latitude, longitude` (decimal points), or tap **Say destination**. Speech recognition only fills the field. Search, check the selected result and confirm **Start route**. Allow precise location during use. The foreground notification has a stop action; the route also stops from this screen. Leaving the page alone does not stop GPS.

Open **Live map** (**Livekaart**) on a compatible BMW/MINI Connected Apps display. Both views use the same rendered bitmap. The rotary control adjusts zoom and a press repeats the direction when voice is enabled, subject to head-unit support. No phone input is injected and vehicle restrictions still apply. The factory map, instrument cluster and HUD are not replaced. This mode does not request MediaProjection; stop any existing screen share first. The route is independent of Google Maps, Waze and other apps.

- The phone uses Android address search, speech recognition and text-to-speech. Providers may process input online. Install a Dutch voice for a Dutch phone or English otherwise. A voice error leaves visual guidance available. Car audio depends on the selected audio source. If notification access was already granted and Spotify is playing, its media session may supply a song title and artist.
- The user-started GPS service continues with the screen off. A stale fix suppresses directions. A missing fix for two minutes ends the session. A sustained deviation can request a new route. This is experimental guidance, not lane guidance, traffic or a substitute for signs. No speed locks are changed.
- Starting or recalculating sends the current and destination coordinates to [FOSSGIS OSRM](https://routing.openstreetmap.de/about.html). Requires internet, no traffic adjustments or uptime guarantee. For private hosting change `road_endpoint` to an HTTPS OSRM base and update the phone disclosure in both languages. Respect the [service terms](https://www.fossgis.de/arbeitsgruppen/osm-server/nutzungsbedingungen/). Use a dedicated routing deployment before broad distribution.
- MapLibre fetches streets and labels from [OpenFreeMap](https://openfreemap.org/). Tile requests disclose the viewed area and the SDK may cache tiles. When tiles are unavailable the app labels a route-only diagram. Data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) (ODbL), [OpenMapTiles](https://openmaptiles.org/). [Report a map error](https://www.openstreetmap.org/fixthemap).

## Hands-free destination handoff

With Hey Google and Voice Match enabled, try “Hey Google, navigeer naar Utrecht Centraal met AAIdrive”. Google determines the receiving app and can open Maps instead, ask for a choice or require an unlock. AAIdrive does not listen for the wake word. The phone [navigation intent](https://developer.android.com/develop/devices/assistant/intents-assistant-nav-app) `android.intent.action.NAVIGATE` with `geo:` can prefill one driving destination. This is not a custom Google App Action. A destination cannot silently replace a trip, prompt for location, start the microphone, or send coordinates to a server. Search and confirm while parked. Unsupported modes, route preferences and intermediate stops are rejected.

To test the receiving side independently from the assistant on a lab phone:

```sh
adb -s <phone> shell am start -W -a android.intent.action.NAVIGATE -d 'geo:0,0?q=Utrecht+Centraal' -p me.hufman.androidautoidrive
```

This test is not evidence that a specific phone or Google account will route a spoken phrase to the app.

## USB while parked

Tap the connection status in the navigation drawer, then **USB connection help**. The shortcut tries the Android USB details page with a general Settings fallback. If an OEM hides that page, unlock the phone, connect a data cable and tap the USB notification. Only select **File transfer / Android Auto** for trusted devices. The optional default in Developer options is system-wide and may be overridden by the manufacturer. No USB debugging is needed. AAIdrive does not change USB modes, request privileged USB access or turn the head unit into an Android Auto receiver.

## Verification

Build the debug and debug AndroidTest APKs using `-PdriveDeviceTests=true`. Run `me.hufman.androidautoidrive.road.RoadDeviceTest` on a disposable phone AVD. `RoadSimulatorTest` is an opt-in two-AVD test. Use the loopback Simulator-kt pair described in [Live map](live-map.md) and pass `-e roadLab yes` with **only** `me.hufman.androidautoidrive.RoadSimulatorTest`. Do not grant screen sharing. Confirm the Utrecht test destination and grant location on the test AVD. Send `adb -s <phone> emu geo fix 5.092031 52.076013` when GPS is requested. Compare both displays, sleep the phone and feed points along the route, e.g. `5.091405 52.075974` followed by `5.090948 52.076287`. Check that directions change on the head unit and `dumpsys media_projection` stays empty. Wake the phone, stop and check the idle screen. Remove the test port mappings. Physical USB behavior, GPS quality, controller response and car audio require a parked hardware check.
