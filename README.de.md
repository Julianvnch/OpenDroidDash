# OpenDroidDash

**Das Android-Tablet im Auto, komplett mit KI neu gebaut. Und du kannst es wieder umbauen, indem du einfach sagst, was du willst.**

[English](README.md) · [Umbauen](REMAKE.md) · [Eigene Werte](PERSONALIZE.md) · [Installieren](docs/INSTALLATION.md) · [Anleitung](docs/MANUAL.md)

![Ein Auto-Tablet mit Tempo, Tempolimit, Straße, silbernem Tesla Model 3 und dem Radiosender WDR 2](docs/images/home.webp)

## Was ist das?

In vielen Autos steckt ein günstiges Android-Tablet als Radio. Die Technik ist in Ordnung, die mitgelieferte Oberfläche meistens
nicht.

OpenDroidDash ersetzt diese Oberfläche: Startseite, Radio, Musik, Telefon, Karte, Fahrten. Entstanden ist es, indem jemand einer
KI, [Claude](https://claude.com/claude-code), beschrieben hat, was der Bildschirm können soll. Hier liegt alles offen, damit du
dasselbe tun kannst: so übernehmen, eine Kleinigkeit ändern oder alles neu gestalten lassen.

![Drei Schritte: sagen, was du willst, KI baut die App um, installieren und losfahren](docs/images/how.de.webp)

Programmieren musst du dafür nicht.

## Gesagt, gebaut

Diese Seiten stecken in der App. Solche Wünsche führen dorthin:

| | |
|---|---|
| **„Das Radio soll aussehen wie eine alte Stereoanlage.“** | **„Ich will das Auto wegwischen und eine Karte sehen.“** |
| ![Radio mit gläserner Senderskala und zwei Metallknöpfen](docs/images/radio-classic.webp) | ![Startseite mit dunkler Karte rund um die eigene Position](docs/images/map.webp) |
| **„Lass jede Straße leuchten, die ich gefahren bin.“** | **„Ich möchte das Auto umlackieren.“** |
| ![Meine Straßen: Stadtplan mit leuchtenden gefahrenen Straßen](docs/images/roads.webp) | ![Einstellungen mit acht Farben für das Tesla Model 3](docs/images/settings.webp) |

Dieselbe Seite in anderen Farben sind zwei Fingertipps in den Einstellungen.

![Startseite mit rotem, blauem, weißem und schwarzem Tesla Model 3](docs/images/cars.webp)

## Mach es zu deinem

Öffne diesen Ordner in [Claude Code](https://claude.com/claude-code) und tippe eins davon:

**`/personalize`** setzt deine eigenen Sachen ein: Auto, Kennzeichen, Farben, Radiosender und die Karte deiner Region. Sie
bleiben in einem Ordner, der nie hochgeladen wird.

**`/remake`** baut die App selbst um. Schreib deinen Wunsch dazu, zum Beispiel:

```
/remake Alles in warmem Weiß und Messing, wie ein Armaturenbrett aus den 60ern
```

Claude zeigt dir erst Entwürfe und baut dann den, den du aussuchst. Für eine andere KI kopierst du den Prompt aus
[REMAKE.md](REMAKE.md) oder [PERSONALIZE.md](PERSONALIZE.md). Dort stehen auch weitere Ideen. Die Prompts sind englisch, die KI
spricht trotzdem deutsch mit dir.

## Was es jetzt schon kann

| | |
|---|---|
| **Fahren** | Tempo, Straße, Ort und Tempolimit ohne Internet. Wird rot, wenn du zu schnell bist |
| **Karte und Fahrten** | Mitlaufende Karte, jede Fahrt mit Strecke und Tempo, alle gefahrenen Straßen |
| **Radio** | UKW mit sechs Ansichten, Senderlogos und eigener Reihenfolge ¹ |
| **Musik** | Player für USB-Sticks und Speicher, Equalizer, Titel anderer Apps |
| **Telefon** | Wählen, Favoriten, Kontakte und Anrufe ¹ |
| **CarPlay** | Öffnet die CarPlay-App deines Geräts |
| **Extras** | Tankbuch, Stoppuhr mit 0–100, Begrüßung beim Start, Sicherung auf USB-Stick |

![Sechs Radio-Ansichten mit den Logos von WDR und 1LIVE](docs/images/radio.webp)

¹ Läuft auf Geräten, deren Radio- und Bluetooth-Apps von `com.hcn` stammen (verbreitet bei MediaTek/AutoChips). Sonst öffnen
die Tasten die Apps, die du auswählst. Weitere Geräte kann die KI dazulernen, siehe [HARDWARE.md](docs/HARDWARE.md).

## Ohne Auto ausprobieren

Nötig sind Java 17, das Android-SDK und ein virtuelles Gerät. Oder du bittest Claude, das einzurichten. Der erste Befehl öffnet
die App am Rechner, der zweite fährt durch **Null Island**, die erfundene Stadt auf allen Bildern.

```bash
scripts/try.sh
```

```bash
scripts/drive.py
```

## Ins Auto bringen

```bash
source scripts/env.sh && ./gradlew :app:assembleRelease
```

Kopiere `app/build/outputs/apk/release/app-release.apk` auf einen USB-Stick und öffne die Datei auf dem Auto-Tablet.
[INSTALLATION.md](docs/INSTALLATION.md) erklärt jeden Schritt und den Weg zurück.

- **Du riskierst wenig.** Es ist zuerst eine normale App. Das Original bleibt installiert, und du entscheidest, wann du umstellst.
- **Es macht notfalls Platz.** Nach drei Abstürzen in zwei Minuten zieht es sich selbst zurück.
- **Es lässt das Auto in Ruhe.** Kein Root, keine Firmware, kein Zugriff auf den CAN-Bus.
- **Deine Daten bleiben bei dir.** Die App darf gar nicht ins Internet. Kein Konto, keine Werbung.

Hebe die Datei `~/.android/debug.keystore` auf deinem Rechner auf. Damit ist die App signiert, und Android nimmt Updates nur mit
demselben Schlüssel an.

## Wie weit es ist

Es ist aus einer privaten Version entstanden, die in einem Auto läuft, auf einem Gerät mit Android 9 und 1280 × 720 Pixeln.
Diese öffentliche Version ist bisher im Emulator getestet. Berichte aus anderen Autos helfen sehr. Es fehlen noch Meilen und Gallonen, eine Anordnung für Rechtslenker und
Hochformat.

Tempo und Limit sind eine Hilfe. Es gelten die Schilder und dein Tacho.

## Lizenzen

Code, Symbole und die fünf gezeichneten Autos: [MIT](LICENSE). Das Tesla Model 3 beruht auf einem
[Foto von Vauxford](https://commons.wikimedia.org/wiki/File:2019_Tesla_Model_3_Performance_AWD_Front.jpg), bearbeitet,
[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Die Senderlogos sind Marken des WDR und fallen nicht unter die
MIT-Lizenz. Alles im Einzelnen: [CREDITS.md](CREDITS.md).

OpenDroidDash gehört nicht zu Tesla, dem WDR, Apple oder einem anderen Hersteller von Autos, Auto-Tablets oder Telefonen.
