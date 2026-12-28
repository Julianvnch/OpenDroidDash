# OpenDroidDash

**The Android tablet in your car, completely rebuilt with AI. And you can rebuild it again, just by saying what you want.**

[Deutsch](README.de.md) · [Rebuild it](REMAKE.md) · [Your values](PERSONALIZE.md) · [Install](docs/INSTALLATION.md) · [Manual](docs/MANUAL.md)

![A car tablet showing speed, speed limit, street, a silver Tesla Model 3 and the radio station WDR 2](docs/images/home.webp)

## What is this?

Many cars have an Android tablet in the dashboard, a "head unit" bought for little money. The hardware is fine, the software
that comes with it usually is not.

OpenDroidDash replaces that software: home screen, radio, music, phone, map, trip log. It was built by describing what the
screen should do to an AI, [Claude](https://claude.com/claude-code). All of it is open here, so you can do the same: take it
as it is, change a detail, or have the whole thing redesigned.

![Three steps: say what you want, AI rebuilds the app, install it and drive](docs/images/how.webp)

You do not need to write code.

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

```bash
source scripts/env.sh && ./gradlew :app:assembleRelease
```

Copy `app/build/outputs/apk/release/app-release.apk` to a USB stick and open it on the car tablet.
[INSTALLATION.md](docs/INSTALLATION.md) explains every step and the way back.

- **You risk little.** It is a normal app at first. The original stays installed, and you decide when to switch.
- **It gets out of the way.** After three crashes within two minutes it steps back on its own.
- **It leaves the car alone.** No root, no firmware, no access to the CAN bus.
- **Your data stays with you.** The app has no internet permission. No account, no ads.

Keep the file `~/.android/debug.keystore` on your computer. It signs the app, and Android only accepts updates with the same key.

## How far it is

It grew out of a private version that runs in one car, on a device with Android 9 and 1280 × 720 pixels. This public version has
so far been tested in the emulator. Reports from other cars help a lot. Still missing: miles and gallons, a layout for right-hand drive, portrait
screens.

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
