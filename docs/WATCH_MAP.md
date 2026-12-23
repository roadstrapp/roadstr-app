# The map on the watch

During navigation, Roadstr can give a small map of the surroundings to SpellboundFit, the phone app of a SpellboundOS watch.
SpellboundFit carries it over its encrypted Bluetooth link and the watch draws it under the directions.

## What leaves Roadstr, and when

- **Off by default:** Settings → Watch.
- **Pulled, never pushed:** SpellboundFit asks about once a second while the map is on the watch's screen. With no trip, or with the
  setting off, the answer is null.
- **To whom:** `WatchMapProvider` answers only the package `dev.spellboundfit` signed with the certificate of its releases (SHA-256
  `d9401071e134c34d3d7d2dceb09f6f28c3201936412a56d60eebb50da181bce0`); any other caller gets a `SecurityException`, including an app
  installed under that name and a SpellboundFit built with a debug key. A new signing key for SpellboundFit needs a change in
  `WatchCompanion` first, unless the key is rotated with the APK signature scheme v3 and keeps the old one in its history.
- **What:** lines and a position in whole metres around an anchor. The anchor's coordinates are not sent.

## Where the streets come from

One Overpass query covers a corridor along the route ahead, through the servers Roadstr already uses. They therefore learn that stretch of
the route. The next query comes at 60% of the stretch, after a new route, or when leaving a fast road (speed below 55 km/h). Refusals and error pages rotate the server, then back off.
With the offline-only setting there is no query, and the map has the route alone.

| Mode | Ahead | Each side | Roads |
|---|---|---|---|
| Walking, transit | 2 km | 250 m | all, paths included |
| Cycling | 4 km | 350 m | all, paths included |
| Driving | 5 km | 500 m | no paths |
| Driving over 80 km/h | 15 km | 600 m | main roads, tertiary, unclassified |

## Provider

Authority `app.roadstr.watchmap`, method `map`. Extra `scene_id` (int): the scene the watch holds, or -1. The answer is a Bundle:

| Key | Type | Meaning |
|---|---|---|
| `scene_id` | int | the scene the position refers to |
| `position` | byte[16] | always present |
| `scene` | byte[] | only if it is not the scene the caller holds; at most 6144 bytes |

## Bytes

Little-endian. `x` is metres east of the anchor, `y` metres north.

**Scene:** `u8` version = 1, `u16` id, `u16` metres across the screen, `u8` flags (bit 0: streets included). Then lines to the end: `u8` kind
(0 route, 1 main road, 2 street, 3 path), `u8` number of points n ≥ 2, `i16 x`, `i16 y`, then n − 1 steps of `i8 dx`, `i8 dy`. Readers skip
kinds they do not know.

**Position:** `u16` scene id, `i16 x`, `i16 y`, `u16` heading (0–359, clockwise from north), `u32` metres left, `u16` minutes left,
`u16` metres to the next manoeuvre.

An example is pinned by tests on both sides (`WatchMapCodecTest` here, `nav_map_test.go` on the watch):

```
scene     0102012c0101 00030000ecff00785000 0203ceff640041004100
position  02010300f9ff0e017011010002006400
```
