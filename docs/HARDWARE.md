# Head units

OpenDroidDash needs Android 5.0 and a landscape screen. It runs best where it was developed: on an AWESAFE PX9 Pro
with a MediaTek MT8163, 1 GB of memory, 1280 × 720 pixels and Android 9, which the unit itself displays as 13.

Head units often claim a newer Android than they have. Settings > System > Diagnostics shows the real one: compare
"Displayed version" with "API level".

| Function | Works with |
|---|---|
| Speed, map, trips, My roads, fuel log, stopwatch | any unit with GPS |
| Music, equalizer | any unit, the equalizer only if the vendor offers Android's |
| Radio page | units with the radio app `com.hcn.autoradio`, [up to November 2025](#units-built-the-same-way) |
| Phone page | units with the Bluetooth service `com.hcn.bluetoothservice` |
| CarPlay field | recognises ZLINK, everything else can be assigned by hand |
| Track titles | apps that report their playback to Android. Some CarPlay apps do not |

On other units, radio and phone open the app you choose. Speed, map and trips stay the same.

## What has been tried

| Unit | Result |
|---|---|
| AWESAFE PX9 Pro, MT8163, Android 9, 1280 × 720 | The private version this project grew out of runs there as launcher. Speed, street and speed limit, recognising CarPlay, radio and music apps are confirmed. The radio and phone pages were built for its apps, but nobody has confirmed them in the car yet |
| Emulator, Android 8.1, 1280 × 720 | Home screen, map, trips, My roads, settings and radio, with a stand-in for the vendor's radio app |
| Emulator, Android 12, 1024 × 600 | Home screen, settings, app list and trip recording work. Radio and phone open the apps of the system |

## Units built the same way

The AWESAFE PX9 Pro is one of many units on a platform called HCN or Hengchen. Three things identify it, all shown on the page about
the device in the Android settings: platform `MT8163`, a build number starting with `AJ_`, an MCU version starting with
`CVD1810-WJ`. The radio and phone pages talk to the vendor's apps of this platform.

| Unit | Build number | MCU version | Source |
|---|---|---|---|
| **AWESAFE PX9 Pro** | `AJ_2024.09.28.12_3_1224` | `CVD1810-WJ_23.12.12_399` | our own unit |
| Junsun V1 PRO.C | `AJ_2024.09.28.12_3_2424` | `CVD1810-WJ_23.12.12_399` | [owner's report](https://github.com/edman01/radio-plus-open/issues/6). Radio app `V.1.0.2409121625`, [the same version](https://github.com/edman01/radio-plus-open/blob/main/docs/COMPATIBILITY.md) as on the AWESAFE |
| Junsun V1 Pro | `AJ_2024.09.28.12_3_2224` | `CVD1810-WJ_23.12.12_399` | [owner's notes](https://github.com/nohren/car-hacking-junsun-v1-pro) |
| Junsun, 1280 × 720 | `AJ_2025.10.11` | `CVD1810-WJ_23.12.12_399` | [forum post](https://www.elektroda.pl/rtvforum/topic4158379.html) |
| ESSGOO, 4 GB | `AJ_2024.12.19.11_3_2424` | `CVD1810-WJ_23.12.12_399` | [forum post](https://xdaforums.com/t/essgoo-aj_2024-12-19-android-14-head-unit.4717901/). It does not name the chip |
| No brand, in a Mercedes, 1024 × 600 | `AJ_2024.12.19.11_3_2224` | `CVD1810-WJ_24.04.24_399` | [forum post](https://xdaforums.com/t/request-for-stable-firmware-for-mt8163-mercedes-head-unit.4761468/) |
| Junsun V1 Plus, chip UIS8581A | `UIS8581_ZE_2026.03.17.12_6` | `ZA001-24.07.04_409` | [owner's report](https://github.com/edman01/radio-plus-open/issues/18). Another chip, also with `com.hcn` apps. With this firmware, Radio opens the vendor's app |

Apart from the AWESAFE, nobody has tried OpenDroidDash on these units. Brands change what is inside without changing the name, so
compare the three values and not the brand.

**Newer firmware:** The radio page sends numbered commands to the vendor's radio app, and newer versions of that app
[number them differently](https://github.com/edman01/radio-plus-open/blob/main/docs/COMPATIBILITY.md). OpenDroidDash therefore checks the version first:

| Version of `com.hcn.autoradio` | Tapping Radio opens |
|---|---|
| up to `V.1.0.2511061418` (November 2025) | our radio page |
| anything newer, such as `V.1.0.2512171412` or `V.1.0.202606171039-mt8163-beta`, or an unknown format | the vendor's radio app |

The phone page does not depend on this. Settings > System > Diagnostics shows the version. Do not install firmware from another unit
to get our radio page, it can make yours unusable.

## Other units

The [second list in the README](../README.md#other-units-by-car) shows units that should work going by the data of their makers. Nobody
has reported on them yet. Very wide screens such as 1920 × 720 are untested, and on Android 13 to 15 it has not run so far.

Before you buy a unit, check four things: real Android instead of Linux, a landscape screen, GPS, and whether it lets you install
apps from a USB stick.

## Report a head unit

1. Settings > System > Diagnostics > **Save report**. The path is shown, a USB stick is written to as well. If that fails,
   photos of the page will do.
2. Read through `opendroiddash-report.txt`. It contains no serial number and no accounts, but a list of your apps.
3. Open an issue with the report and what works and what does not.

## Teach OpenDroidDash another radio or phone app

Only the vendor's app knows how its hardware is addressed. Diagnostics > **Export apps** copies the apps of your head unit
to a USB stick, so you or Claude can look for a service that other apps may use. The apps are only read, never changed or
started. They belong to their makers: use them for your own analysis and do not upload them here.

Then add a class next to [`FmRadio`](../app/src/main/java/app/opendroiddash/radio/FmRadio.java) or
[`BtLink`](../app/src/main/java/app/opendroiddash/phone/BtLink.java), and a stand-in under `testapps/` for the emulator.

Do not try commands you do not understand on services for the CAN bus, steering wheel buttons or MCU.
