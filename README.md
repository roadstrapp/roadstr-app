# Roadstr

**Roadstr** is an open-source, decentralised navigation app for Android, built on the [Nostr protocol](https://nostr.com/).  
It combines real-time GPS turn-by-turn navigation with community-sourced traffic alerts published as Nostr events, public-transport journeys, on-device AI voice guidance, Lightning Network tips for contributors, and privacy-first map data powered by OpenStreetMap. Road reports use one event format shared with [Roadbeacon](https://github.com/jooray/roadbeacon) ([nips/road-events.md](https://github.com/jooray/roadbeacon/blob/main/nips/road-events.md)) and can, experimentally, travel over a MeshCore LoRa radio.

> **Version 1.9.0** — Android only. A native Kotlin app (Jetpack Compose and MapLibre Native) since 1.0; 1.2 adds Explore, optional Journey achievements and private offline voice search, 1.2.1 adds a surveillance-camera report category and fixes the order of the spoken start and arrival announcements, 1.2.2 brings the speed-limit sign back when the public Overpass servers are down, defaults the screen brightness to 75% and draws road reports with illustrations instead of emoji, 1.2.3 redraws the Journey badges and the rotating coin, 1.3.0 shares one road-event format with Roadbeacon, lets votes decide how long a report stays on the map, can use MeshCore Open as the radio link, enlarges the speed-limit sign and route line, and closes several privacy and hardening gaps, 1.4.0 never recalculates a route into a U-turn on a motorway, moves the driven part of the route and the distance to an exit smoothly, counts that distance down in round numbers, and keeps the names of businesses and places found by search, 1.5.0 adds a map compass (north-up or direction of travel) and a “My location” button in the route planner, tightens privacy and link handling, and fixes many navigation, GPS, routing, search, offline-map, Nostr and MeshCore problems, 1.5.1 fixes map compass toggling and cursor sync and speeds up AOSP GNSS fix acquisition (no Google Play Services), 1.5.2 follows protocol 1 of the MeshCore Local API, so it pairs with the current servers, and translates many more screens into Slovak, 1.5.3 is a maintenance release with rebuilt offline speech libraries, 1.6.0 adds an optional navigation map for SpellboundOS watches via SpellboundFit, 1.7.0 gives that map only to the signed SpellboundFit, encrypts the street names kept on the phone, fixes favourites sync between accounts and takes the old Flutter app out of the APK, 1.8.0 opens the `geo:` links of other apps, and 1.9.0 understands whole search requests in everyday words, finds places that take Bitcoin or Lightning and says when a place will probably be closed on arrival.
> The Flutter app of the 0.5.x line lives on the branch [`flutter-maintenance`](https://github.com/roadstrapp/roadstr-app/tree/flutter-maintenance).

See the complete migration and release history in [CHANGELOG.md](CHANGELOG.md).

## Screenshots

Rome, with a simulated position on the Colosseum and a drive to St. Peter's Basilica. Zapstore reads these from `fastlane/metadata/android/en-US/images/phoneScreenshots`.

<p>
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/01-map.jpg" width="23%" alt="The map, with the cursor inside the Colosseum">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02-route.jpg" width="23%" alt="Driving route from the Colosseum to St. Peter's, 11 minutes">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/03-navigation.jpg" width="23%" alt="Turn-by-turn guidance along Viale Aventino">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/04-place.jpg" width="23%" alt="Place card for St. Peter's Basilica">
</p>

---

## What 1.0 changed

1.0 replaced the Flutter app with a native Kotlin app that has the same package name (`app.roadstr`) and is signed with
the same key, so Android installs it **over** an existing 0.5.x without losing anything:

- **Your data comes over once, on the first start.** A short-lived reader opens the old app's storage and brings the identity
  (when it was an Amber login), saved places, parking spot, settings, search history, queued reports, the Lightning wallet
  string, routing keys and the favourites-sync settings. Nothing in the old files is changed or deleted. If something cannot be
  read, the app says so and offers *Try again* or *Continue without importing*; it never starts with a silently empty profile.
- **Sign-in is Amber or a bunker, never a private key.** The Android signer app Amber (NIP-55) and remote signers (NIP-46,
  a `bunker://` link) keep your key outside Roadstr. The login with a pasted `nsec` was removed on purpose: an app that holds
  the key can leak it, and the JVM can neither wipe it from memory nor sign in constant time. An install that was logged in with
  an `nsec` comes over logged out, with a one-time notice; everything else still imports. The Flutter branch keeps the old login.
- **Navigation goes on with the screen off.** The trip, the voice and the GPS live outside the screen, held by a foreground
  service, so locking the phone, rotating it or swiping the app away does not end a trip.
- **Update path and way back.** If a release ever has to be undone, Android cannot go to a lower version code, so a rollback
  build with a higher code is prepared first (see [docs/kotlin-rewrite/RELEASE_TOOLING.md](docs/kotlin-rewrite/RELEASE_TOOLING.md)).

### How far it has been checked

**Roadstr 1.0.** The Kotlin rewrite was validated extensively on a Pixel 10 running Android 17, with the device session covering the
production update path, migration, navigation and the surrounding integrations:

- The in-place update from 0.5.11, profile-preserving migration and rollback were exercised end to end.
- Background and screen-off navigation, task removal, rotation, landscape, GPS, voice, search, place cards, OSRM routes,
  saved places, cross-device sync, settings, language switching, Amber login/logout and the voice model were exercised.
- The native routing stack, offline packages, saved routes, Tankful JSON destinations, road-event flows, Nostr integrations,
  release identity and signed update path were validated with device checks plus the automated suites.
- OpenStreetMap speed cameras and ZTL/ZAC/limited-traffic warnings are in the Kotlin app, including restricted route colouring,
  live inside/nearby notices and bounded Overpass caching (road events reported by people are there too).
- Known limits are product behavior rather than missing validation: road guidance is held in memory if Android kills the
  process, while active transit guidance has encrypted recovery; translations have not been reviewed by native speakers
  (Irish and Maltese are the least reliable).

**Roadstr 1.1.** About 1,400 JVM tests and about 940 Dart tests pass. Beyond that, what has and has not met the real world:

- *Public transport.* Transitous planning, a live departure board, a Ravenna–Bologna journey, manual guidance with replanning and a
  saved snapshot were exercised on a physical device on 2026-10-12; Entur passed an opt-in live probe in Oslo the same day. The
  TalkBack, large-font, landscape, screen-off voice and process-recovery checks are still to be run, and production-wide use of the
  public Transitous endpoint needs coordination with its operators
  ([docs/kotlin-rewrite/TRANSIT_RESTORE.md](docs/kotlin-rewrite/TRANSIT_RESTORE.md)).
- *Interoperability.* Roadstr and Roadbeacon write the same kind 1315/1316 events; the compact radio frame is checked against the
  shared conformance vectors ([docs/interoperability/vectors/road-events-v1.json](docs/interoperability/vectors/road-events-v1.json)),
  generated by an implementation independent of both apps.
- *MeshCore.* **Not tested on real hardware.** The protocol client and the bridge are covered by tests against a simulated radio
  written from MeshCore's documentation; the Android Bluetooth layer has never run on a device. The checklist for real radios is in
  [docs/interoperability/MESHCORE_NOSTR.md](docs/interoperability/MESHCORE_NOSTR.md).
- *Sharing the radio with MeshCore Open.* This needs an app on the phone that serves the
  [MeshCore Local API](https://github.com/jooray/meshcore-local-api). A ready-made one is
  [MeshCore Hub](https://zapstore.dev/apps/today.cypherpunk.meshcorehub), a third-party build by
  [jooray](https://github.com/jooray) of MeshCore Open with the local API proposed in
  [zjs81/meshcore-open#628](https://github.com/zjs81/meshcore-open/pull/628), radio reconnection changes of its own, and the API
  switched on from the start. It is not the official MeshCore Open, and the Roadstr project does not maintain it. It has its own
  package (`today.cypherpunk.meshcorehub`) and installs next to the official app; keep only one of the two connected to the radio.
  Get it from [Zapstore](https://zapstore.dev/apps/today.cypherpunk.meshcorehub) or
  [GitHub](https://github.com/jooray/meshcore-open/releases/latest). It serves protocol 1 of the spec: pairing with it needs Roadstr
  1.5.2 or later. If #628 is merged, the official MeshCore Open will offer the API too.

The details, risk by risk, are in [docs/kotlin-rewrite/RISKS.md](docs/kotlin-rewrite/RISKS.md) and
[docs/kotlin-rewrite/FEATURE_PARITY.md](docs/kotlin-rewrite/FEATURE_PARITY.md).

---

## Features

✅ shipped · 🧪 experimental, off by default

| Feature | Status |
|---|---|
| OpenStreetMap rendering (light & dark) with MapLibre Native — 3D tilt, rotation, native styling | ✅ |
| Real-time GPS navigation — turn-by-turn, also with the screen off | ✅ |
| OSRM driving, walking and cycling routes | ✅ |
| GraphHopper (self-hosted + cloud) routing | ✅ |
| OpenRouteService routing | ✅ |
| Multi-route alternatives with traffic preview | ✅ |
| Route planner (A → B with freeform waypoints) | ✅ |
| Saved routes — encrypted plans, destinations and waypoints | ✅ |
| Offline routing — verified packages and on-device Valhalla engine | ✅ |
| External JSON destinations — Tankful handoff into route planning | ✅ |
| `geo:` links from other apps — a calendar event, contact or chat position opens as a destination to confirm, an address as a search | ✅ |
| Requests in everyday words, 27 languages — "add a stop for coffee", "pharmacy open at 10pm", "café that takes Lightning, open when I get there" — with a warning on places probably closed when you arrive | ✅ |
| Speed-adaptive zoom | ✅ |
| Live speed-limit display (explicit OSM `maxspeed` data; unknown stays unknown) | ✅ |
| Speed cameras reported by the community (kind 1315) | ✅ |
| Speed cameras from OpenStreetMap data | ✅ Kotlin app (bounded Overpass cache; baseline, not a community report) |
| Surveillance cameras reported by the community (kind 1315; published to relays only, never over the MeshCore radio) | ✅ |
| ZTL / ZAC / limited-traffic-zone warnings and restricted route colouring (OSM/Overpass) | ✅ |
| Map-element overlays — traffic lights, pedestrian crossings, speed bumps (OSM) and the altitude readout; the *Map element overlays* card in Settings is closed by default and the altitude readout is off by default | ✅ |
| Destination pin on the map while a route is planned or followed | ✅ |
| Lighter navigation rendering — the vehicle cursor animation is drawn at its 30 fps source cadence instead of the display's refresh rate, to save battery | ✅ |
| On-device AI voice guidance (Kokoro-82M; Piper / Thorsten-Voice for German) | ✅ |
| Nostr road events — kind 1315 (reports) / 1316 (confirmations) | ✅ |
| One road-event format (kind 1315/1316) shared with Roadbeacon — six decimals, no `alt`, two-tag votes ([spec](https://github.com/jooray/roadbeacon/blob/main/nips/road-events.md)) | ✅ |
| MeshCore LoRa radio — receive and send road reports over a paired MeshCore radio, or share the radio with MeshCore Open on the same phone through its local API, with or without internet, and optional bridges to the Nostr relays that never change a report's author (experimental, off by default, **not yet tested on real radios**) | 🧪 |
| Nostr login — Amber (NIP-55) or a remote signer (NIP-46 via `nostrconnect://` or `bunker://`); no private key in the app | ✅ |
| Public transport — Transitous (worldwide) and Entur (Norway) planning, stop search and live departure boards (Transitous), active multimodal guidance and saved-journey comparison; online only | ✅ |
| Lightning Network zaps for road-event contributors | ✅ |
| Nostr Wallet Connect (NIP-47) | ✅ |
| Address & POI search (Nominatim, position-biased) | ✅ |
| Category / brand POI search near current position (Overpass) | ✅ |
| Place search in plain language, along the route, optional web results | ✅ |
| Place info with native OSM details + restricted in-app Wikipedia reader | ✅ |
| Contextual POI details — Lightning/Bitcoin, parking, EV connectors, access and amenities | ✅ |
| Weather conditions along the route (Open-Meteo) | ✅ |
| Saved places — list, edit and delete in Settings, plus a saved parking spot (local-only) | ✅ |
| Encrypted favourites export (JSON, optional password) | ✅ |
| Encrypted cross-device favourites sync (Nostr, NIP-44) | ✅ |
| Search history | ✅ |
| Speedometer HUD with five styles | ✅ |
| Light + Dark themes — Nostr Violet & Bitcoin Orange, auto dark mode | ✅ |
| 27 languages (all EU official languages + RU, JA, ZH) | ✅ |
| Navigation notification in the Android shade | ✅ |
| Collaborative report corrections — owner-signed updates + third-party edit requests | ✅ |
| Activity inbox — zaps and confirmations received on your own reports | ✅ |
| Customisable vehicle cursor — styles, colours, animated walking mode | ✅ |
| Explore — browse the places around an area you choose, by category, with provider fallback and visible failures | ✅ |
| Journey — opt-in tracking of validated distance per mode of transport, with seventeen achievements; stays on the phone | ✅ |
| Journey sync — encrypted (NIP-44) history shards across your devices over Nostr, a separate opt-in | 🧪 |
| NIP-58 badges — a client for definitions, awards and profile badges; Roadstr issues no official badges yet | 🧪 |
| Offline voice search — speech recognised on the phone (Parakeet TDT 0.6B v3, 25 languages), after an optional 485 MB model download; falls back to the phone's recogniser (**not yet tried on a phone**) | 🧪 |
| Downloadable offline maps — worldwide Geofabrik/Shortbread MBTiles catalog, 34k+ local city index, resumable verified downloads and local MapLibre rendering | ✅ |
| Map on the watch — share position, route and surrounding streets with SpellboundFit for a SpellboundOS watch during navigation (off by default, *Settings → Watch*; [details](docs/WATCH_MAP.md)) | ✅ |

---

## Roadmap

### Offline map evolution

Roadstr now browses the live Geofabrik hierarchy, enriches it locally with GeoNames administrative areas and 34,000+ cities,
downloads official Shortbread MBTiles extracts, and renders installed archives without a network connection. VersaTiles,
OpenMapTiles and custom Roadstr HTTPS manifests remain visible provider choices; regional VersaTiles builds and self-hosted
OpenMapTiles catalogs can be imported through the advanced manifest flow. A future package revision can add fully local
glyph/sprite bundles for richer offline labels without changing the download format.

### Public-transport coverage

Roadstr reads Transitous rather than maintaining a private timetable silo, so every compatible operator feed added upstream
becomes available to Roadstr without an app release. The practical contribution path — finding a stable GTFS/NeTEx URL,
adding the regional source, attaching realtime data and validating the pull request — is documented in
[Adding public-transport coverage](docs/TRANSIT_DATA.md). Next: agree expected load and terms with the Transitous operators before
broad use of their public endpoint, an optional self-hosted MOTIS endpoint, and the remaining device checks. Offline transit
routing is deliberately out of scope ([plan](docs/kotlin-rewrite/TRANSIT_RESTORE.md)).

### Road reports beyond the internet

MeshCore support exists but has only met a simulated radio. Next, in this order: run the hardware checklist on real radios,
validate publishing the compatible copy on public relays, and translate the newest texts, which exist in English and Italian only
([specification](docs/interoperability/MESHCORE_NOSTR.md)).

---

## What is in this repository

```
android/app/src/main/kotlin/app/roadstr/   # the app (Kotlin, Jetpack Compose)
├── core/          # pure logic with no Android dependency: Nostr protocol (NIP-01/04/19/44/46/47/57/78, BIP-340),
│                  # the road-report interoperability codec and MeshCore companion protocol (core/protocol/interop,
│                  # core/protocol/meshcore), watch-map binary codec (core/watchmap), routing and search protocols,
│                  # navigation phrases, discovery
├── feature/       # one package per screen or flow: home, map, navigation (HUD, host), onboarding, place, profile,
│                  # report, route, saved, savedroute, savedtransit, offline, search, settings, transit, performance,
│                  # voice, web, wikipedia, activity, history, discovery
├── service/       # I/O: Nostr relays, remote signer (bunker), zaps and NWC, MeshCore radio and bridge, routing, search,
│                  # public transport (Transitous, Entur), offline packages, location, hazards, watch-map street/scene
│                  # source (service/watchmap), notifications and the navigation foreground service
├── storage/       # preferences, secrets, saved places, history, pending reports
├── migration/     # the reader of the old (Flutter) app's data, transactional and fail-closed
└── startup/       # the launcher activity, the one-time profile import, the guidance runtime holder, WatchMapProvider
android/app/src/test/                      # JVM tests of all of the above (about 1,400 cases)
native-android/                            # the road-test app (same shell, own stores) and the optional GeckoView variant
lib/                                       # the reader of the 0.5.x data (Dart) and the translations (ARB)
test/                                      # Dart contract tests that pin the generated resources, the build and the docs
tools/kotlin_rewrite/                      # generators for the Android string resources and test fixtures, release audit
tools/interop/                             # independent generator of the road-report test vectors (stdlib-only Python)
docs/                                      # plans, decisions, risks, watch-map protocol (WATCH_MAP.md) and rewrite notes
archive/                                   # the Flutter app of 0.5.x, not built (see archive/README.md)
docs/interoperability/                     # the road-report / MeshCore specification and its golden test vectors
```

**What is still Dart.** The app is Kotlin. The Flutter app of 0.5.x is kept for reference in [`archive/flutter`](archive/README.md)
and is not part of any build; `.gitattributes` leaves it out of GitHub's language bar. The Dart that remains is the reader of the
0.5.x data (`lib/migration`, about 40 KB, run once on the first start after that update), the contract tests and the generators of
the Android string resources.

---

## Nostr protocols

| NIP | Purpose |
|---|---|
| NIP-01 | Base relay protocol (REQ / EVENT / EOSE / CLOSE) |
| NIP-04 | Legacy symmetric encryption for NWC pay requests, and for signers that only speak it |
| NIP-19 | Bech32 key encoding (npub) |
| NIP-40 | `expiration` on road events — when relays may drop them; not how long a marker is shown |
| NIP-44 | Versioned encryption (v2) — favourites sync, negotiated NWC and the remote-signer channel |
| NIP-46 | Nostr Connect — signer-initiated `bunker://` and client-initiated `nostrconnect://`, over persistent relay sockets |
| NIP-47 | Nostr Wallet Connect — pay Lightning invoices from any compatible wallet |
| NIP-55 | Android Signer Application — Amber integration |
| NIP-57 | Zap receipts — Lightning tips attached to kind-1315 road events |
| NIP-78 | Arbitrary app data (kind 30078) — encrypted favourites snapshot |
| kind-1315 | Road event report (police, speed camera, traffic jam, accident, hazard…), in the layout shared with Roadbeacon |
| kind-1316 | Road event confirmation / dismissal (`e`, `status`) |
| kind-1317 | Correction to a report, signed by its original author — the only edit that is authoritative |
| kind-1318 | Correction *requested* by someone else; takes effect only once the author answers with a 1317 |

---

## Building

You need a JDK 17, the Android SDK (platform 36, build tools), the Android NDK `27.1.12297006` and the
[Flutter SDK](https://docs.flutter.dev/get-started/install): the build goes through Flutter because the APK carries the Flutter
engine that reads the old app's data once.

```bash
git clone https://github.com/roadstrapp/roadstr-app.git
cd roadstr-app
flutter pub get

flutter build apk --release
# or, only the Kotlin side and one ABI:
cd android && ./gradlew :app:assembleRelease -Ptarget-platform=android-arm64
```

A signed release uses `android/key.properties` (copy `android/key.properties.template` and fill in the keystore); it is never
committed. `./build_release.sh` builds the four APKs (universal, arm64-v8a, armeabi-v7a, x86_64), checks package, version,
certificate, ABIs and 16 KB alignment, and writes the SHA-256 sums; it publishes nothing.

Tests:

```bash
flutter test                                   # Dart contract tests (resources, build, docs)
cd android && ./gradlew :app:testDebugUnitTest # Kotlin JVM tests
tools/kotlin_rewrite/audit_android_release.sh --source-only
python3 -I tools/interop/gen_road_event_vectors.py | cmp - docs/interoperability/vectors/road-events-v1.json   # road-event vectors are current
```

After editing a translation (`lib/l10n/*.arb`), regenerate the Android resources:

```bash
for g in tools/kotlin_rewrite/generate_android_*_strings.dart; do dart run "$g"; done
```

---

## Routing providers

Selectable from **Settings → Routing provider**:

| Provider | API key required |
|---|---|
| OSRM (public) | No |
| GraphHopper (self-hosted) | No — provide your server URL |
| GraphHopper Cloud | Yes |
| OpenRouteService | Yes |

OSRM is the default and requires no configuration. All providers support car, cycling
and walking profiles.

**Public transport** is routed separately: by [Transitous](https://transitous.org/), a community-run service that
aggregates openly published timetables worldwide, and, for journeys wholly inside Norway, by Entur's national journey planner.
Neither needs an account or an API key. They are queried for public-transport journeys, for stop and departure
information, and for transit stops that match a place search (see [Privacy](#privacy)). Coverage depends on which operators
publish open data for an area; where none is published, the app reports that plainly rather than implying no service exists.
Public-transport routing is online only; a saved journey stays readable offline as a labelled snapshot.

---

## Voice guidance — on-device AI

Roadstr ships optional on-device text-to-speech. Nothing is sent to a cloud API and no audio leaves the phone. Two engines are
used, because no single open model covers every language the app is translated into:

| Engine | Languages | Model |
|---|---|---|
| [Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) | Italian, English, Spanish, French, Japanese, Chinese, Portuguese | ~82 MB, shared across all seven |
| [Piper](https://github.com/OHF-Voice/piper1-gpl) — Thorsten-Voice "Martin" | German | ~63 MB |

Both run with ONNX Runtime; phonemisation uses eSpeak NG through a JNI bridge compiled as an Android native library. The model
is downloaded on demand from **Settings → Navigation voice → Voice model**, checked against its size and SHA-256, and reused if
it is already on the phone (an update from 0.5.x keeps it). Kokoro offers a male or female voice and a 6-stage speed control;
French has only the female voice, German only Martin. Instructions are spoken as navigation guidance, so they are not drowned by
music, and a phrase in progress is finished when the trip ends. For languages neither engine covers, instructions stay as text.

The committed eSpeak libraries are reproducible from pinned upstream commits:

```bash
tools/build_espeak_android.sh
```

The script requires Android NDK `27.1.12297006`, removes host paths and debug symbols, and rebuilds all three supported ABIs plus
the compact language-data archive. Every Android build verifies their SHA-256 digests before `preBuild`.

---

## Voice search — on-device speech recognition

The microphone button in search turns speech into a query. With the optional model installed
(*Settings → Voice search → Download the model*, 485 MB, once) Roadstr recognises it **itself, on the phone**, using
NVIDIA's Parakeet TDT 0.6B v3 (25 European languages, CC-BY-4.0) through an embedded engine; no audio leaves the device.
Without the model, on a phone the engine cannot run on (it needs 64-bit Arm and 3 GB of RAM), for a language it does not
know, or if anything fails, the button uses the speech recogniser your phone provides, as it always did.

The engine is a separate, reusable project: [`roadstrapp/offline-speech-to-text`](https://github.com/roadstrapp/offline-speech-to-text),
`engine/`. Roadstr vendors its source and the binaries built from it, with a script that rebuilds them byte for byte
([third_party/offline-stt-engine](third_party/offline-stt-engine/README.md)). How it works, what it asks of the phone, and what has
and has not been measured: [docs/offline-voice-search.md](docs/offline-voice-search.md).

---

## Themes

Four built-in themes, selectable from **Settings → Theme**:

| Theme | Description |
|---|---|
| Light · Nostr Violet | Default light theme, purple (#8B5CF6) accent |
| Light · Bitcoin Orange | Light theme, Bitcoin orange (#F7931A) accent |
| Dark · Nostr Violet | Dark theme, purple accent |
| Dark · Bitcoin Orange | Dark theme, Bitcoin orange accent |

The dark themes render the same OpenStreetMap tiles as the light ones, recoloured on
the device (lightness inverted, hue rotated back) rather than fetched from a separate
dark-tile service. CARTO's anonymous dark endpoint was used until 0.5.0, when it began
serving an "API KEY REQUIRED" watermark instead of tiles without warning — exactly the
kind of third-party dependency this app avoids elsewhere.

**Auto dark mode** (enabled by default) switches to the matching dark variant at local sunset and back at sunrise, calculated from the device's GPS position using the NOAA solar position algorithm. Toggleable from **Settings → Theme**.

---

## Lightning Network

Users can tip road-event reporters with Bitcoin over the Lightning Network:

1. Roadstr fetches the reporter's Lightning address (`lud16`) from their Nostr kind-0 profile.
2. It resolves the LNURL-pay endpoint and attaches a NIP-57 zap request (kind-9734) signed by the user's signer (Amber or bunker) if the user is logged in.
3. Payment is sent via **NWC (NIP-47)** if a wallet URI is configured: Roadstr verifies the wallet info event, prefers NIP-44 v2 and retains NIP-04 only for a verified legacy advertisement. Otherwise it falls back to a `lightning:` deep link that opens any installed Lightning wallet.
4. The LNURL server publishes a kind-9735 zap receipt to Nostr relays once the invoice is settled.

To connect a wallet, paste a `nostr+walletconnect://…` URI from a compatible wallet (Alby Hub, Mutiny, Cashu NWC) in **Settings → Lightning → Nostr Wallet Connect**.

## Place search in plain language

Roadstr understands searches such as "vegan restaurants near me", "pharmacy open now",
"petrol stations along the route", "restaurants in <town>" or "café that takes Lightning, open when I get there". The words are
read by a deterministic parser with one word list per language, with no model and no server of ours.
Seven languages (English, Italian, German, French, Spanish, Portuguese, Dutch) have a full word list;
the other twenty have a smaller one with the common places, days, hours and distances, and English words work everywhere. None has
had a native-speaker review yet
([docs/world-discovery/LOCALIZATION_REVIEW.md](docs/world-discovery/LOCALIZATION_REVIEW.md)); when
nothing is recognised the ordinary search runs.

- **Where places come from.** OpenStreetMap, through Nominatim (the town, with a pause of 1.1 s between calls and no autocomplete) and Overpass (the places, one query plus at most one widening). Some searches find few places because few are tagged for them; the list says so.
- **Along the route.** "Along the route" searches the stretch still ahead, as one request. Places are ranked by the detour they cost and show how far ahead they are. "Add a stop" searches there too, and "no more than 5 minutes" limits the detour.
- **Open when you arrive.** In every search the hours are read at the time you would get there: an estimate from the route's average pace, or from the distance, without traffic. A place that would be closed, or closes within a quarter of an hour, stays in the list and on its card with "probably closed when you arrive"; if you asked for an open place it comes after the others. You can also name a day or an hour ("supermarket open on Sunday", "pharmacy open at 10pm"). Hours with a public-holiday rule are used, except on days that are a holiday in many countries; national holidays are not known.
- **Any order, any wording.** The parser reads building blocks (a command, a kind of place, conditions, where, when, how far), not fixed sentences. The requests it is tested on are in [requests.tsv](android/app/src/test/resources/discovery/requests.tsv). Prices and ratings are not in OpenStreetMap, so "cheap" and "best" are ignored.
- **Paying with Bitcoin.** "Bitcoin", "BTC" or "sats" find places tagged `currency:XBT` in OpenStreetMap; "Lightning", "LN", "Cashu" or "zaps" find `payment:lightning`. It works alone ("bitcoin near me") or with a kind of place. Only places with the tag are listed, and because they are few the search goes further: 30 km around you if there is little nearby, or, along the route, the whole trip still ahead and 5 km to each side. For a place to eat or drink, the others that take the same payment follow. Overpass then receives a simplified line of the rest of your route.
- **Web results (optional, off by default).** You can point Roadstr at a [SearXNG](https://docs.searxng.org/) instance you choose (*Settings → Search → Web results in search*); none is built in. It receives your search words, the name of your town for "near me" searches, your language and the safe-search level, never your coordinates, and it is asked only when you agree. Roadstr never asks for Google engines, but an instance you do not control may still use them behind the scenes. Results that match a place on the map are linked to it; a name that matches only by name is offered as "could this be…?" and never merged.
- **In-app browser (optional build variant).** By default a web result opens in your own browser. `native-android/gradlew-geckoview :app:assembleDebug` builds a variant that draws pages inside the app with [GeckoView](https://geckoview.dev/) in a private session that keeps nothing, denies every permission and pop-up, and can offer "navigate here" when a page states where a place is. It is about 130 MiB bigger (debug builds, one ABI), needs Android 8, has not been run on a device yet ([measurements](docs/world-discovery/MEASUREMENTS.md)), and `native-android/verify-geckoview-variant.sh` checks what must stay true of both builds.

The plan, the audit and every decision taken are in [docs/world-discovery/](docs/world-discovery/).

---

## Privacy

- **No accounts, no central servers, no telemetry/analytics SDKs** — the app talks directly to public Nostr relays, OSM tile/Overpass servers, the chosen routing provider and, when Offline areas is opened, the selected map provider. Nothing is collected or sent to Roadstr itself.
- **GPS coordinates are read locally but are sent to third-party services as part of normal operation**: the routing provider (origin/destination), the FOSSGIS Valhalla server (the position during navigation, for the live speed limit, and, when a recalculated route would start with a U-turn, to tell whether the road is a motorway), Overpass (periodic position pings during navigation, for live speed limits, speed cameras, traffic lights, pedestrian crossings, speed bumps, restricted zones and POI search; also the fallback for the motorway check), and Open-Meteo (for the weather row). None of these requests carry an account or persistent identifier — but if your threat model requires hiding your IP-linked location from those services, use a VPN (the onboarding flow suggests one). Saved favourites and the parking spot never leave the device unless you explicitly export or sync them.
- **Public-transport services see what you ask them.** A journey, a stop search, a departure board or a live check sends the query, the coordinates and the travel time to Transitous, or to Entur inside Norway, and those servers also see your IP address. **A normal place search also asks Transitous for matching transit stops**, sending the words you searched and the position the search is biased towards, so that stops can be listed with the other results. The onboarding screen and every itinerary panel say so.
- **Journey stays on your phone unless you ask otherwise.** Tracking and Journey sync are two separate switches, both off by default. Sync publishes encrypted shards (NIP-44, to your own key) that reveal your public key, the time and the approximate size, not routes or places; relays may keep them after you delete your local history. See [docs/journey-nostr.md](docs/journey-nostr.md).
- **Offline voice search sends no audio anywhere.** Speech is recognised on the phone by an embedded engine. The network requests are the model download, once, from `huggingface.co` (which sees your IP address, nothing you say), and the street names of your area, from Overpass, once a month per area: the request names the centre of a cell about 5 km across, never your position and never your words. The street names are kept encrypted on the phone, under file names that do not tell the area. The microphone permission is asked for the first time you use it and the microphone is open only while the listening card is shown. Without the model, the microphone button hands over to your phone's own recogniser, which is whatever your phone's vendor provides. See [docs/offline-voice-search.md](docs/offline-voice-search.md).
- **Zapping contacts the reporter's Lightning server — only when you zap.** A Lightning address in a Nostr profile names a server chosen by the reporter, and zapping means asking it for an invoice, so it sees your IP address and the time. Roadstr does not do this just because you opened a report: the zap total of someone else's report is not looked up (checking it needs the same server), so it starts at zero and grows with what you zap. The total of your own reports is looked up, from your own server. Use a VPN or Tor if you do not want a reporter's server to see your address when you zap.
- **Road events are pseudonymous** — published under the user's Nostr public key with no additional personal metadata, and every event received from a relay is signature-verified before being trusted (relays cannot forge reports under someone else's identity).
- **Favourites sync is end-to-end encrypted** (NIP-44) to the user's own key — relays storing the synced snapshot see only ciphertext.
- **The app never holds your Nostr private key.** You sign in with Amber or a remote signer (bunker), and signing happens there. The only secret Roadstr keeps for a bunker is its own pairing key, encrypted with the Android Keystore; a private key left by an earlier build is erased on the first start.
- **Web results are opt-in.** Off by default, with no instance built in. When you switch them on, the instance you chose receives your search words, the name of your town for "near me" searches, your language and the safe-search level, and the search engines it uses may see them too. Names found in the results may then be looked up on OpenStreetMap (a name and a town, at most three per search). The optional in-app browser runs pages in a private session, stores nothing after it closes, and asks for no permission on a page's behalf. To run your own instance, see [docs/world-discovery/SELF_HOSTING.md](docs/world-discovery/SELF_HOSTING.md).
- **Road reports are public and linkable** — publishing a report sends its exact coordinates, timestamp, content and Nostr public key to public relays. This is pseudonymous, not anonymous, and relay retention cannot be guaranteed.
- **The optional MeshCore radio is public too, and not anonymous.** Anything sent over it can be read by anyone in radio range, with or without internet: position, time and the public key that signed the report. Roadstr asks once, in plain words, before it transmits or bridges anything; every radio feature is off until you turn it on, and the Bluetooth permission is only requested when you pair a radio. A one-time key (never stored) can sign the compatible copy so it is not linked to your account — that hides who, not where or when. See [the interoperability specification](docs/interoperability/MESHCORE_NOSTR.md).
- **Map on the watch is opt-in and pull-only.** Off by default (*Settings → Watch*). When turned on, `WatchMapProvider` (`app.roadstr.watchmap`) answers only `dev.spellboundfit` signed with its release certificate, and only during an active trip, returning lines and a position in whole metres around an anchor whose coordinates stay on the phone. Surrounding streets along the route ahead are fetched from the same Overpass servers Roadstr already uses (one request for a long stretch, rotated and backed off on errors); with the offline-only setting nothing is requested and the watch receives the route alone. See [docs/WATCH_MAP.md](docs/WATCH_MAP.md).

---

## Localisation

Roadstr is fully localised in 27 languages covering all EU official languages plus Russian, Japanese, and Chinese:

`bg` `cs` `da` `de` `el` `en` `es` `et` `fi` `fr` `ga` `hr` `hu` `it` `ja` `lt` `lv` `mt` `nl` `pl` `pt` `ro` `ru` `sk` `sl` `sv` `zh`

Translations live in `lib/l10n/app_<locale>.arb` and feed the Android string resources (see [Building](#building) for the commands). A test fails if any language lacks a key of the English template or changes its placeholders. Texts that exist only in the Kotlin app (the start-up screens, the bunker login) live in `tools/kotlin_rewrite/native_recovery_translations.dart`.

The voice-search texts exist in all 27 languages (`tools/kotlin_rewrite/native_speech_translations.json`). The newest texts of the other features — the interoperability and MeshCore settings, Explore, Journey, Watch, the performance profile and the latest public-transport additions — exist in English and Italian; the other 25 languages show the English text until they are translated. No language has had a full native-speaker review.

---

## Troubleshooting

**The update says "protected data unavailable" or "could not bring your data over"**  
Nothing was erased. Restart the phone and choose *Try again*; *Continue without importing* starts empty and leaves the old
data on the phone untouched.

**GPS unavailable**  
The app requests location permission on first launch. If denied, go to *Settings → Apps → Roadstr → Permissions → Location* and
grant **Precise** location. Roadstr uses a foreground navigation service and does not need permanent background-location access.

**Navigation stops when the screen turns off**  
It should not. Allow notifications for Roadstr (the trip is held by a foreground service with a notification), and check that
battery optimisation is not set to restrict the app.

**Map tiles don't load**  
Check your internet connection. Tiles are fetched at runtime from OpenStreetMap; the dark themes recolour those same tiles on the device.

**Amber shows "invalid request"**  
Ensure your version of Amber supports NIP-55. Roadstr uses the `get_public_key`, `sign_event` and NIP-44 methods.

**A bunker login says the bunker did not answer**  
For a pasted link, check that it starts with `bunker://` and names at least one `wss://` relay. Alternatively choose
*Open signer app* and approve Roadstr's `nostrconnect://` offer. Ensure the signer is online and approve the request there;
public relays can still rate-limit or be temporarily unavailable.

**A MeshCore radio is not found or will not connect**  
MeshCore is experimental and has not been tested on real radios. Check that the radio runs companion firmware (version 1.12 or
later), is on, close to the phone and not connected to another app, and that Roadstr has the *Nearby devices* permission. Roadstr
reports "firmware too old" when the radio does not know channel datagrams. The steps are in
[docs/interoperability/MESHCORE_NOSTR.md](docs/interoperability/MESHCORE_NOSTR.md).

**Voice guidance not working**  
Download the voice models from *Settings → Navigation voice → Voice model*. Voice is available for Italian, English, Spanish,
French, Japanese, Chinese, Portuguese and German; other languages keep text instructions on screen.

---

## Contributing

Pull requests are welcome. For significant changes please open an issue first to discuss the proposal.

Code style:
- All doc-comments and inline comments in **English**.
- Complex algorithms should have numbered step comments.
- Nostr protocol references should cite the relevant NIP.
- Fixes for the Flutter 0.5.x line go to `flutter-maintenance`.

---

## Licence

[MIT](LICENSE) — free to use, study, modify, redistribute and sell, as long as the
copyright and licence notice stay with the copies. Roadstr is fully open source.

Third-party components keep their own licences, listed in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). In particular the on-device voice
bundles eSpeak NG (GPL-3.0-or-later), so an APK that includes it has to honour the
GPL for that component.

---

## Acknowledgements

- [OpenStreetMap](https://www.openstreetmap.org/) contributors for map data
- [OSRM](https://project-osrm.org/) for the open-source routing engine
- [Nominatim](https://nominatim.org/) for geocoding
- [Overpass API](https://overpass-api.de/) and its public mirrors for speed limits, speed cameras and POI queries
- [Open-Meteo](https://open-meteo.com/) for weather data, free and API-key-free
- [Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) for the on-device TTS model
- [Piper](https://github.com/OHF-Voice/piper1-gpl) and [Thorsten-Voice](https://www.thorsten-voice.de/) for the German on-device voice
- [MapLibre](https://maplibre.org/) for the vector rendering engine (MapLibre Native on Android)
- [Photon](https://photon.komoot.io/) for typo-tolerant geocoding
- [SearXNG](https://docs.searxng.org/) for the optional, self-chosen web results
- [GeckoView](https://geckoview.dev/) by Mozilla for the optional in-app browser
- [eSpeak NG](https://github.com/espeak-ng/espeak-ng) for phonemisation
- [Nostr protocol](https://nostr.com/) and all NIP authors
- [Jetpack Compose](https://developer.android.com/jetpack/compose), [OkHttp](https://square.github.io/okhttp/), [ONNX Runtime](https://onnxruntime.ai/) and [Bouncy Castle](https://www.bouncycastle.org/) for the native app
- [flutter_map](https://pub.dev/packages/flutter_map) and Flutter, for the 0.5.x line
- [Amber](https://github.com/greenart7c3/Amber) for the Android Nostr signer
