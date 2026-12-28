# OpenDroidDash

**The Android tablet in your car, completely rebuilt with AI. And you can rebuild it again, just by saying what you want.**

### [⬇ Download the app](https://github.com/Julianvnch/OpenDroidDash/releases/latest)

[Deutsch](README.de.md) · [Rebuild it](REMAKE.md) · [Your values](PERSONALIZE.md) · [Install](docs/INSTALLATION.md) · [Manual](docs/MANUAL.md)

![The home screen before and after the sentence "Everything in warm white and brass, like a 1960s dashboard."](docs/images/before-after.webp)

One wish, two drafts to choose from, and the app changes its look. This one is ready to try: [designs](designs/README.md).

## What is this?

Older cars are often still good, only their radio is from another time: no CarPlay, no map, a tiny display. That is why there are
replacement units for many models. They are Android tablets in the shape of the original radio. You take the old one out, plug
the new one in, and the car has a touchscreen with CarPlay and Android Auto.

The hardware is usually fine. The software that comes with it often is not.

OpenDroidDash replaces that software: home screen, radio, music, phone, map, trip log. It was built by describing what the
screen should do to an AI, [Claude](https://claude.com/claude-code). All of it is open here, so you can do the same: take it
as it is, change a detail, or have the whole thing redesigned.

![A car tablet showing speed, speed limit, street, a silver Tesla Model 3 and the radio station WDR 2](docs/images/home.webp)

![Three steps: say what you want, AI rebuilds the app, install it and drive](docs/images/how.webp)

You do not need to write code.

## Which units and cars does it fit?

What counts is the tablet, not the car. The same tablet is sold under many brands, with a frame for each car.

### Supported units

| Unit | Status |
|---|---|
| **AWESAFE PX9 Pro** (MT8163) | ✅ Runs. OpenDroidDash was developed on this unit |
| **Junsun V1 PRO.C** (MT8163) | Same platform, even the same version of the radio app |
| **Junsun V1 Pro** (MT8163) | Same platform. The name is also used for units with another chip |
| **ESSGOO** with a build number `AJ_…` | Same platform |
| **Units without a brand** with MT8163 and `AJ_…` | Same platform |
| **Junsun V1 Plus** (UIS8581A) | Another chip, related apps for radio and phone. Our radio page only up to firmware from November 2025 |

Only the AWESAFE has been tried. The others are built the same way according to their owners' reports, so the radio and phone pages
have a good chance there too. If the radio app on a unit is newer than the ones we know, OpenDroidDash opens that app instead of
its own radio page. If you have one, [tell us how it went](https://github.com/Julianvnch/OpenDroidDash/issues/new?template=problem.md).

**Is yours one of them?** Open the Android settings of the unit, then the page about the device. It fits if the platform is `MT8163`,
the build number starts with `AJ_` and the MCU version with `CVD1810-WJ`.
The V1 Plus shows other values. Sources and details: [HARDWARE.md](docs/HARDWARE.md).

### Other units, by car

Any unit with **real Android, 5.0 or later**, a landscape screen and GPS should work. Radio and phone then usually open the apps
that came with it. Some examples that meet this according to their makers:

| Car | Example of a unit | Android | Screen |
|---|---|---|---|
| VW Golf 5 and 6, Passat B6 and B7, Polo 5, Touran, Tiguan, some Skoda and Seat | [XTRONS PX74MTVGS](https://xtrons.com/product/volkswagen-seat-skoda-android-14-octa-core-4gb-ram-64gb-rom-global-4g-lte-solution-px74mtvgs/) | 14 | 1280 × 720 |
| BMW 3 Series E90 to E93 | [Eonon GA9465B](https://www.eonon.com/Android-Car-GPS/Vehicle-Specific-GPS/Eonon-BMW-E90-E91-E92-E93-Android-10-Car-Stereo-9-Inch-IPS-Full-Touchscreen-Car-GPS-Navigation-Head-Unit-with-Built-in-Apple-Car-Auto-Play-DSP.html) | 10 | 1024 × 600 |
| BMW 5 Series E39 | [XTRONS IDS7039BL](https://xtrons.com/product/bmw-e39-android-15-octa-core-64gb-rom-ips-screen-carplay-android-auto-ids7039bl/) | 15 | 1024 × 600 |
| Mercedes A-Class W169, B-Class W245, Vito and Viano W639, Sprinter W906 | [XTRONS IMHP94M245](https://xtrons.co.uk/product/xtrons-9-android-14-car-stereo-for-mercedes-benz-volkswagen-crafter-8-core-8gb-ram-128gb-ssd-wireless-carplay-android-auto-dual-bluetooth-inclinometer-imhp94m245/) | 14 | 1280 × 720 |
| Fiat 500 (2007 to 2015) | [XTRONS IQ7450FLCP](https://xtrons.com/product/fiat-500-qualcomm-665-android-14-octa-core-8gb-ram-256gb-rom-hdmi-output-iq7450flcp/) | 14 | 1024 × 600 |
| Mazda 3 (2004 to 2009) | [Eonon GA9451B](https://www.eonon.com/Android-Car-GPS/Vehicle-Specific-GPS/Eonon-Mazda-3-Android-10-Car-Stereo-9-Inch-IPS-Full-Touchscreen-Car-GPS-Navigation-Radio-with-Built-in-CarPlay-and-DSP.html) | 10 | 1024 × 600 |
| Toyota RAV4 (2007 to 2011) | [Dasaita 8″](https://www.dasaita.com/products/dasaita-8-inch-car-stereo-for-toyota-rav4-2007-2011-lhd-8gb-128gb) | 13 | 1280 × 720 |
| Cars with a standard double-DIN slot | [ATOTO S8 9″](https://www.atotodirect.com/products/atoto-s8-android-double-din-car-stereo) | 13 | 1280 × 800 |

**None of the units in this second list has been tested yet.** They are examples, not recommendations. Check with the seller that
the unit fits your year and trim.

It does **not** run on

- CarPlay radios with Linux instead of Android. They look the same but cannot install Android apps. Look at the operating system before
  you buy.
- the screen your car maker built in. The Tesla in the pictures is a picture, the app does not run in a Tesla.

## Say it, get it

These pages are in the app. Wishes like these lead to them:

| | |
|---|---|
| **"Make the radio look like an old hi-fi."** | **"Let me swipe the car away for a map."** |
| ![Radio page with a glass tuning scale and two metal knobs](docs/images/radio-classic.webp) | ![Home screen with a dark map around the current position](docs/images/map.webp) |
| **"Light up every road I have driven."** | **"Let me repaint the car."** |
| ![My roads: the town map with driven roads in yellow-green](docs/images/roads.webp) | ![Settings with eight colours for the Tesla Model 3](docs/images/settings.webp) |

Same screen, other colours: two taps in the settings.

![The home screen with a red, blue, white and black Tesla Model 3](docs/images/cars.webp)

## Make it yours

Open this folder in [Claude Code](https://claude.com/claude-code) and type one of these:

**`/personalize`** puts your own things in: your car, number plate, colours, radio stations and the map of your region. They
stay in a folder that is never uploaded.

**`/remake`** changes the app itself. Add your wish, for example:

```
/remake Everything in warm white and brass, like a 1960s dashboard
```

Claude shows you drafts first and builds the one you pick. With another AI, copy the prompt from [REMAKE.md](REMAKE.md) or
[PERSONALIZE.md](PERSONALIZE.md). There you also find more ideas.

Built a look of your own? [Show it here](designs/README.md#add-yours).

## What it can do now

| | |
|---|---|
| **Drive** | Speed, street, place and speed limit without internet. Turns red when you are too fast |
| **Map and trips** | Moving map, every trip with route and speed, all the roads you have driven |
| **Radio** | FM radio with six views, station logos and your own order ¹ |
| **Music** | Player for USB sticks and storage, equalizer, track titles from other apps |
| **Phone** | Dial pad, favourites, contacts and calls ¹ |
| **CarPlay** | Opens the CarPlay app of your device |
| **Extras** | Fuel log, 0–100 stopwatch, greeting at start, backup to USB stick |

![Six radio views with the logos of WDR and 1LIVE](docs/images/radio.webp)

¹ Works on devices whose radio and Bluetooth apps come from `com.hcn` (common with MediaTek/AutoChips). On others the buttons
open the apps you choose. AI can teach it more devices, see [HARDWARE.md](docs/HARDWARE.md).

## Try it without a car

You need Java 17, the Android SDK and a virtual device. Or simply ask Claude to set it up. The first command opens the app on
your computer, the second one drives through **Null Island**, the made-up town in all pictures.

```bash
scripts/try.sh
```

```bash
scripts/drive.py
```

## Put it into your car

1. [Download the APK](https://github.com/Julianvnch/OpenDroidDash/releases/latest), or build your own version, see below.
2. Copy it to a USB stick and open it on the car tablet.
3. The app starts with the map of a made-up island. For your own region, [load a map](#the-map-of-your-region).

[INSTALLATION.md](docs/INSTALLATION.md) explains every step and the way back.

- **You risk little.** It is a normal app at first. The original stays installed, and you decide when to switch.
- **It gets out of the way.** After three crashes within two minutes it steps back on its own.
- **It leaves the car alone.** No root, no firmware, no access to the CAN bus.
- **Your data stays with you.** The app has no internet permission. No account, no ads.

### The map of your region

A computer with Java 17 builds it from OpenStreetMap. Any area from [download.geofabrik.de](https://download.geofabrik.de) works:

```bash
scripts/map.sh europe/germany/bremen
```

Copy the file `personal/assets/strassen.bin` to a USB stick, plug it into the car tablet and tap **Settings > Map > Map from USB
stick**. You do not have to rebuild the app for this. Outside Germany, districts can be missing and limits in mph stay empty.

### Your own version

```bash
source scripts/env.sh && ./gradlew :app:assembleRelease
```

The result is `app/build/outputs/apk/release/app-release.apk`. Your computer signs it with its own key, and Android only accepts
updates with the same key. So keep the file `~/.android/debug.keystore`. If the downloaded app is already installed, back up to a
USB stick, uninstall it and then install yours.

## How far it is

It grew out of a private version that runs in one car, on a device with Android 9 and 1280 × 720 pixels. This public version has
so far been tested in the emulator. Reports from other cars help a lot. Still missing: miles and gallons, a layout for right-hand drive, portrait
screens.

If you like the idea, a star helps other people find it.

Speed and limits are an aid. What counts are the signs on the road and your speedometer.

## For developers

Plain Java 8 and XML without libraries, about 1.8 MB, Android 5.0 and later. The interface is English and German, comments in
the code are German. [CLAUDE.md](CLAUDE.md) holds the rules and background for the AI, [CONTRIBUTING.md](CONTRIBUTING.md)
shows where to find what.

## Licenses

Code, icons and the five drawn cars: [MIT](LICENSE). The Tesla Model 3 is based on a
[photo by Vauxford](https://commons.wikimedia.org/wiki/File:2019_Tesla_Model_3_Performance_AWD_Front.jpg), changed,
[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Station logos are trademarks of WDR and not covered by the MIT
License. Everything in detail: [CREDITS.md](CREDITS.md).

OpenDroidDash is not affiliated with Tesla, WDR, Apple or any maker of cars, car tablets or phones.
