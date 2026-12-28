# Contributing

Reports from other car tablets, translations, new pages, new looks and fixes are all welcome, no matter whether you or an AI
wrote them. Please try them out before you open a pull request.

- **A bug or a head unit that behaves differently:** open an issue and attach the diagnostic report (Settings > System >
  Diagnostics > Save report). It contains no serial number and no accounts, but it lists your installed apps. Have a look
  before you post it.
- **A look of your own:** see [designs](designs/README.md#add-yours).
- **A change:** keep it small, run the build, tests and lint, add a screenshot if it is visible.

```bash
./gradlew :app:assembleRelease :app:testDebugUnitTest :app:lintRelease
```

Please do not add vendor apps, firmware, real number plates, your `personal/` folder, or pictures and logos without a license
that allows it (then with a line in [CREDITS.md](CREDITS.md)).

Comments in the code are German for historical reasons. English comments in new code are fine. The rules in
[CLAUDE.md](CLAUDE.md) apply to people as well.

## Where to find what

| Package | Task |
|---|---|
| `MainActivity` | Home screen: speed, car, map, three fields |
| `ui` | Side bar, scaling, colours, type, base of all pages |
| `speed` | GPS speed and its display |
| `street` | Offline map: street, place, limit (`StreetFinder`), driven roads (`DrivenRoads`) |
| `map` | Moving map and its settings |
| `trips` | Recording (`TripService`), storage, trip page, My roads |
| `media`, `library` | Playing track of any app, own music player |
| `sound` | Equalizer |
| `radio` | FM radio through the vendor's service, six views (`RadioStyle`), stations and logos |
| `phone` | Phone page through the vendor's Bluetooth service |
| `fields`, `apps` | What the buttons open, recognising CarPlay, radio, navigation and phone apps |
| `fuel` | Fuel log |
| `car` | Shape, paint, plate, greeting |
| `sport` | Stopwatch and 0–100 |
| `backup` | Backup to a USB stick |
| `settings`, `home` | Settings, becoming and leaving the default launcher |
| `diagnostics` | Device report, exporting vendor apps for your own analysis |
| `safety` | Emergency exit after repeated crashes |

## Why it is built this way

- **Not a launcher at first.** The launcher entry (`HomeAlias`) is disabled in the manifest and only switched on from the
  settings. Installing alone changes nothing on the head unit.
- **Trips survive a power cut.** Every point is appended, every ten points are flushed. After a stop of less than ten
  minutes the same trip goes on.
- **Restoring in two steps.** A backup is unpacked and checked first, and put in place at the next start before anything
  reads the old data.
- **One service, only for trips.** With the screen off and the car standing still, the GPS switches off after two minutes.
- **No stale speed.** After four seconds without a GPS fix the display shows "--".
