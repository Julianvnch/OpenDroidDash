# OpenDroidDash

Android launcher for car tablets (head units), built with AI and meant to be rebuilt with AI. Plain Java 8 and XML, no
libraries, minSdk 21, targetSdk 31, no internet permission.

Two kinds of wishes: values such as car, plate, stations and map go into `personal/`, skill `personalize`. A new look, a new
page or a different car tablet changes the app itself, skill `remake`.

## Rules

- Personal values (plate, town, stations, photos, logos, map) belong into `personal/`, never into `app/src/main`. Do not
  commit `personal/`. To set it up, use the skill `personalize`.
- No real plates and no private places in this repository. Pictures and logos of others only with a license that allows it and
  a line in `CREDITS.md`. The WDR stations are the example that comes with the app, more do not belong here.
- Never touch firmware, MCU or CAN bus, need no root. The vendor's launcher must always stay reachable.
- No new runtime dependency and no internet permission without a very good reason.
- Head units are slow (1 GB of memory, four slow cores): no work on the main thread, no overdraw, no large bitmaps.
- Readable at a glance: large type, few elements, nothing that moves without a reason while driving.

## Commands

```bash
source scripts/env.sh
./gradlew :app:assembleRelease :app:testDebugUnitTest :app:lintRelease   # everything has to pass
scripts/try.sh                                                           # emulator with stand-in apps
scripts/drive.py                                                         # simulated drive on the demo map
```

## Good to know

- **Sizes** are for a screen of 1024 × 600 dp. `ui/DesignScale` converts to the real display, because head units often
  report a wrong density.
- **Colours** live in `res/values/colors.xml`. Code that draws gets them from `ui/Palette`, never as numbers. Exceptions are
  instruments with a dial of their own (`radio/GaugeView`, `radio/GlassScaleView`, `sport/DialView`) and the plate and traffic signs.
- **Texts**: English in `res/values`, German in `res/values-de`. Every text needs both. Numbers, dates and money go through
  `util/Words`.
- **Comments** in the code are German and say why, not what. Match the surrounding style.
- **Defaults** live in `res/values/personal.xml`, `Personal` reads them. What the user picks in the app wins.
- **Overlay**: `app/build.gradle` adds `personal/res` and `personal/assets` to both build types, which override `main`.
- **Map**: `assets/strassen.bin`, format in `street/StreetMap`, written by `scripts/RoadMap.java`. The date 19700101 marks
  the fictional demo map. Every other map shows the OpenStreetMap credit, which the license requires.
  A map from a USB stick (`street/MapImport`) takes precedence over the one in the APK.
- **Cars**: the Model 3 is a photo prepared by `scripts/model3`, the other shapes are rendered by `scripts/CarStudio.java`.
  `car/CarImage` paints them and mounts the plate. Corners of the plate and
  the headlights are in `res/values/scene_*.xml`.
- **Radio and phone** talk to services of the vendor (`com.hcn.…`), see `radio/FmRadio` and `phone/BtLink`. In the emulator
  the apps in `testapps/` stand in for them. Never install those on a head unit.
- **Unit tests** use the demo map and `src/test/resources/fahrten.csv`. Create both together with
  `java scripts/RoadMap.java demo app/src/main/assets/strassen.bin app/src/test/resources/fahrten.csv`.
