# Upstream issue status

Snapshot of 62 open issues at `BimmerGestalt/AAIdrive` (baseline `cc81d8e`). These are upstream links, not issue IDs in this fork. No upstream issues have been closed. A change here is **not** evidence that the original hardware symptom is resolved.

## Changes in this fork, including partial fixes (24)

| Upstream | Scope and remaining verification |
| --- | --- |
| [#957](https://github.com/BimmerGestalt/AAIdrive/issues/957) Spotify Playlist not fully loaded initially | Page until all tracks arrive, not just the first short page. Check 437 tracks on first open. |
| [#954](https://github.com/BimmerGestalt/AAIdrive/issues/954) OneUI 8.5 kills app every 30 minutes | Restart after a sticky-service restart. Test on One UI for at least 30 minutes; this cannot prevent OEM process kills. |
| [#939](https://github.com/BimmerGestalt/AAIdrive/issues/939) Doesn't connect to the car until you open the app | Resume discovery after service restart. Verify cold connection with the phone locked. |
| [#917](https://github.com/BimmerGestalt/AAIdrive/issues/917) Cant browse/search Spotify library + Unable to grant "Ability to browse Spotify library" | Keep authorization after transient failures and individual 403s. Test account access and library search separately. |
| [#911](https://github.com/BimmerGestalt/AAIdrive/issues/911) Wrong indication of gearbox mode BMW | Show the reported gear number, not a D/S prefix guessed from chassis mode. True selector mode remains unknown. |
| [#797](https://github.com/BimmerGestalt/AAIdrive/issues/797) Unable to select a different song from a Spotify playlist that is playing | Select the correct duplicate queue entry. Compare two identical tracks in the middle of a playlist. |
| [#796](https://github.com/BimmerGestalt/AAIdrive/issues/796) how to debug bluetooth problem for mybmw connect to car's app function | Share a redacted connection summary from Support; no Bluetooth trace. |
| [#729](https://github.com/BimmerGestalt/AAIdrive/issues/729) AddressSearcher is blocking | Use cancellable async geocoding in the phone flow and a timeout. Calendar retains its synchronous interface. |
| [#695](https://github.com/BimmerGestalt/AAIdrive/issues/695) Shuffle Current Play list and skipping | Use track URI for shuffled playback. Check repeat selections and context changes with Smart Shuffle. |
| [#626](https://github.com/BimmerGestalt/AAIdrive/issues/626) Notifications show only once per app per session | Refresh notification state on removal and updated keys. Retest a second post from the same app. |
| [#619](https://github.com/BimmerGestalt/AAIdrive/issues/619) AAIdrive disconnect after a while | Bounded discovery retry; verify with long drives and actual dropouts. |
| [#584](https://github.com/BimmerGestalt/AAIdrive/issues/584) Spotify doesn't show any content without internet connection | Bound remote reads and retain partial queues; Spotify offline APIs still limit browsing. |
| [#577](https://github.com/BimmerGestalt/AAIdrive/issues/577) Mapbox ETA and Remaining Distance Information | Estimate remaining route length and time from step geometry. Requires a separate Mapbox build and road test. |
| [#539](https://github.com/BimmerGestalt/AAIdrive/issues/539) Custom Map navigation should include Next Turn information | Show the upcoming Mapbox instruction from route steps and hide guidance far off route. No automatic rerouting. |
| [#536](https://github.com/BimmerGestalt/AAIdrive/issues/536) Widescreen map (and screen mirroring) crashes the headunit on EntryEvo_ID5 | Pace large frames, discard superseded windows. Verify on a parked EntryEvo ID5, starting in narrow mode. |
| [#510](https://github.com/BimmerGestalt/AAIdrive/issues/510) App Only works when Phone is connected before engine start | Retry discovery when the service is restarted. Check both ignition and phone startup orders. |
| [#464](https://github.com/BimmerGestalt/AAIdrive/issues/464) Spotify Artist Radio - skipToIndex not working | Use track URI on radio rather than relying on a stable index. Verify next-track context. |
| [#377](https://github.com/BimmerGestalt/AAIdrive/issues/377) Always needs more translations | New controls have English and Dutch strings; the full translation backlog remains. |
| [#338](https://github.com/BimmerGestalt/AAIdrive/issues/338) Adding an "Export Log" option  button | On-demand redacted diagnostics via the share sheet. Intentionally excludes raw logcat and message content. |
| [#282](https://github.com/BimmerGestalt/AAIdrive/issues/282) Navigation integration | Phone launch and navigation notification display, not native Android Auto video projection. |
| [#216](https://github.com/BimmerGestalt/AAIdrive/issues/216) Flitsmeister integration | Open Flitsmeister, try geo handoff and display navigation-category notifications. No direct speed-camera feed. |
| [#134](https://github.com/BimmerGestalt/AAIdrive/issues/134) Readme could use a little revamp | Added fork-specific installation, build, navigation limits and issue tracking. |
| [#21](https://github.com/BimmerGestalt/AAIdrive/issues/21) Refactor car event tests to be cleaner | Acknowledge earlier list writes in the multiple-focus test and assert on the actual asynchronous transport; wider cleanup pending. |
| [#8](https://github.com/BimmerGestalt/AAIdrive/issues/8) Notification states get stacked up | Refresh the active item without repeatedly opening its details. Retest repeated notifications on iDrive. |

## Needs hardware, a provider or further evidence (23)

| Upstream | Scope and remaining verification |
| --- | --- |
| [#951](https://github.com/BimmerGestalt/AAIdrive/issues/951) Google app does not launch on Samsung S24 FE | Check assistant resolution and Android background-start denial on the S24 FE. |
| [#940](https://github.com/BimmerGestalt/AAIdrive/issues/940) AAIDrive with latest Mini app | Compare connection capabilities with current MINI app and head unit. |
| [#927](https://github.com/BimmerGestalt/AAIdrive/issues/927) Navigazione | Confirm desired guidance and whether the head unit exposes navigation. |
| [#923](https://github.com/BimmerGestalt/AAIdrive/issues/923) AAiDrive immediately disconnects upon loss of traction | Collect a time-correlated parked diagnostic after an occurrence. Do not induce traction loss. |
| [#892](https://github.com/BimmerGestalt/AAIdrive/issues/892) Any way to connect without "My Mini" | Needs an alternative supported MINI connection mechanism. |
| [#884](https://github.com/BimmerGestalt/AAIdrive/issues/884) Amazon music artwork intermittently displayed | Collect a media-session artwork change trace, not a Spotify queue trace. |
| [#870](https://github.com/BimmerGestalt/AAIdrive/issues/870) Car information - display DPF information (active/requested regeneration) | Needs a verified diesel particulate filter signal on supported models. |
| [#869](https://github.com/BimmerGestalt/AAIdrive/issues/869) BMW f34 2014 | Confirm Apps option and connection type on the F34. |
| [#834](https://github.com/BimmerGestalt/AAIdrive/issues/834) ID4 - Google Pixel 7 Android 15 - USB device not supported | Test USB negotiation with Pixel 7 and ID4. |
| [#816](https://github.com/BimmerGestalt/AAIdrive/issues/816) Id6 Samsung s23 ultra connection issues | Identify which My BMW connection step fails on ID6. |
| [#793](https://github.com/BimmerGestalt/AAIdrive/issues/793) Galaxy S22 ultra causes my NBT unit to reboot. | Needs NBT diagnostics; do not reproduce a reboot while driving. |
| [#772](https://github.com/BimmerGestalt/AAIdrive/issues/772) Notificaciones de Whasapp no aparecen en mi ID5 | Check notification access, visibility and WhatsApp channels on the reporting device. |
| [#749](https://github.com/BimmerGestalt/AAIdrive/issues/749) Spotify GetPlaylistUri only works properly up to 50 user playlists | Existing code calls getNext(); confirm pagination past 50 with current service responses. |
| [#728](https://github.com/BimmerGestalt/AAIdrive/issues/728) ID4 HUD Shows artist instead of track | Verify ID4 HUD field mapping against the same track on the main display. |
| [#700](https://github.com/BimmerGestalt/AAIdrive/issues/700) Spotify search not working | Needs Spotify API access and an account-specific search test. |
| [#595](https://github.com/BimmerGestalt/AAIdrive/issues/595) Wireless USB Connection? | Requires a separate wireless transport solution. |
| [#588](https://github.com/BimmerGestalt/AAIdrive/issues/588) AAIDRIVE_LIKED_SONGS gets messed up | Compare liked tracks before and after resync with duplicates and unavailable tracks. |
| [#469](https://github.com/BimmerGestalt/AAIdrive/issues/469) Assistant not working | Verify assistant launch permissions and foreground fallback on the target OS. |
| [#452](https://github.com/BimmerGestalt/AAIdrive/issues/452) Sound Quality - HD Audio | Audio codecs and negotiation depend on the head unit and handset. |
| [#417](https://github.com/BimmerGestalt/AAIdrive/issues/417) biblioteca (listas, artistas, canciones) de spotify vacia. | Recheck real Spotify scopes and regional catalog access. |
| [#388](https://github.com/BimmerGestalt/AAIdrive/issues/388) Improve Spotify Free behavior | Check actual free-tier remote playback constraints. |
| [#92](https://github.com/BimmerGestalt/AAIdrive/issues/92) Can the Connection Wizard detect IDrive7 somehow? | Requires an identifiable capability signal before a supported connection. |
| [#69](https://github.com/BimmerGestalt/AAIdrive/issues/69) Integrate with HeadUnit Reloaded | Requires a separate projection receiver, not the current image transport. |

## Open feature or design work (15)

| Upstream | Scope and remaining verification |
| --- | --- |
| [#885](https://github.com/BimmerGestalt/AAIdrive/issues/885) Jellyfin features | Explore Jellyfin browse/search support. |
| [#658](https://github.com/BimmerGestalt/AAIdrive/issues/658) Add Spotify pause functionality? | Verify pause controls for each Spotify playback context. |
| [#460](https://github.com/BimmerGestalt/AAIdrive/issues/460) Spotify: screen usage optimization in 'now playing' view - consideration of splitscreen status | Adapt artwork placement to active split-screen dimensions. |
| [#434](https://github.com/BimmerGestalt/AAIdrive/issues/434) Spotify Web API memoization | Define invalidation for cached search and playlist responses. |
| [#373](https://github.com/BimmerGestalt/AAIdrive/issues/373) Easily recall previous search results | Consider session-only search history. |
| [#362](https://github.com/BimmerGestalt/AAIdrive/issues/362) Spotify shortcut for search current artist | Add an explicit search by current artist action. |
| [#331](https://github.com/BimmerGestalt/AAIdrive/issues/331) Parse Android 11's Notification Smart Replies | Distinguish assistant-generated replies from app-provided choices. |
| [#320](https://github.com/BimmerGestalt/AAIdrive/issues/320) Feature idea: Companion app for BT support of older vehicles | Needs a companion device and transport design. |
| [#287](https://github.com/BimmerGestalt/AAIdrive/issues/287) Audiobook artwork fit issue | Test square and portrait artwork fitting. |
| [#253](https://github.com/BimmerGestalt/AAIdrive/issues/253) Integrating BMW's Online Search/Google Search possible? | Assess compatible search providers and licensing. |
| [#191](https://github.com/BimmerGestalt/AAIdrive/issues/191) Adding Spotify/other Apps Branding title | Explore optional media-source branding. |
| [#119](https://github.com/BimmerGestalt/AAIdrive/issues/119) Add a UI to choose apps to trigger notification alerts | Provide per-app alert selection. |
| [#75](https://github.com/BimmerGestalt/AAIdrive/issues/75) Better marketing visibility | Publishing and community outreach, not an app bug. |
| [#57](https://github.com/BimmerGestalt/AAIdrive/issues/57) Yanosik in the app | Validate provider and navigation notification format. |
| [#13](https://github.com/BimmerGestalt/AAIdrive/issues/13) Implement a better UI for Buffering songs | Distinguish buffering from pause in playback UI. |
