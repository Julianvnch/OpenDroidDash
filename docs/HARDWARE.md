# Head units

OpenDroidDash needs Android 5.0 and a landscape screen. It runs best where it was developed: Android 9 on a MediaTek MT8163
with 1 GB of memory and 1280 × 720 pixels.

Head units often claim a newer Android than they have. Settings > System > Diagnostics shows the real one: compare
"Displayed version" with "API level".

| Function | Works with |
|---|---|
| Speed, map, trips, My roads, fuel log, stopwatch | any unit with GPS |
| Music, equalizer | any unit, the equalizer only if the vendor offers Android's |
| Radio page | units with the radio app `com.hcn.autoradio` |
| Phone page | units with the Bluetooth service `com.hcn.bluetoothservice` |
| CarPlay field | recognises ZLINK, everything else can be assigned by hand |
| Track titles | apps that report their playback to Android. Some CarPlay apps do not |

On other units, radio and phone open the app you choose. Speed, map and trips stay the same.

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
