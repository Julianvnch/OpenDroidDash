# Installation on the head unit

You need an APK: [download the latest one](https://github.com/Julianvnch/OpenDroidDash/releases/latest) or [build your own](../README.md#your-own-version).
An older version is updated and keeps its data, as long as both come from the same place, so both downloaded or both built on
the same computer. Otherwise make a [backup](MANUAL.md#backup), uninstall the old one and install the new one.

Leave entries such as "Local update", "MCU update" or "CAN bus update" on the head unit alone. They replace firmware, not
apps.

## With a USB stick

1. Format the stick with FAT32. This erases it.
2. Copy the APK to the top level of the stick. Nothing named `update….zip` should be on it.
3. Plug it into the head unit while parked with the ignition on.
4. Open the file manager of the head unit ("Files", "File Manager" or "APK Installer"), choose the stick, tap the APK.
5. If Android asks about unknown apps, allow them for this file manager. Then "Install" and "Open".

## With ADB over Wi-Fi

1. Connect head unit and computer to the same Wi-Fi, for example the hotspot of your phone.
2. On the head unit, tap the build number under Settings > About seven times and switch on USB debugging. Some units ask
   for a code that only the seller knows. Then use the stick.
3. Read the IP address in the Wi-Fi settings, connect and install:

   ```bash
   adb connect 192.168.43.50:5555
   ```

   ```bash
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```

4. Switch USB debugging off again.

## First start

1. Open OpenDroidDash as a normal app. The original launcher stays active.
2. Tap **CarPlay**, **Radio** and **Music**, then navigation and phone on the left. If a field says "Choose app", pick the
   right one. Settings > Fields changes it later.
3. Tap **Allow GPS** and allow the location while using the app. The first fix can take a few minutes outdoors. From then on
   OpenDroidDash records trips, shown by a small icon in the status bar.
4. For streets and limits of your own region: put the [map](../README.md#the-map-of-your-region) on a USB stick, then Settings >
   Map > Map from USB stick. The app restarts by itself. From Android 11 on, the file has to be in the folder
   `Android/data/app.opendroiddash/files` of the stick.
5. For track titles of other apps: Settings > System > Track titles, then switch on "OpenDroidDash track titles". Android warns
   that the app can read notifications. OpenDroidDash only uses titles and media buttons. From Android 13 on, first open the app
   info of OpenDroidDash and choose "Allow restricted settings" at the top right.
6. When everything works: Settings > System > Switch launcher > "Set up OpenDroidDash as home screen", choose OpenDroidDash and
   "Always". Leave the ignition on for another 20 seconds, Android saves this choice with a delay.

## Back to the original launcher

- **Once:** Settings > System > Switch launcher > "Open original".
- **For good:** Settings > System > Switch launcher > "Return to the original for good".
- **OpenDroidDash does not react:** Android settings > Apps > OpenDroidDash > Uninstall. The original takes over again. After three
  crashes within two minutes OpenDroidDash steps back on its own.
- **With ADB:** `adb uninstall app.opendroiddash`

Uninstalling deletes trips, fuel log and settings. Make a [backup](MANUAL.md#backup) before, and unplug the stick.
