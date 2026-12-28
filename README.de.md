# OpenDroidDash

**Das Android-Tablet im Auto, komplett mit KI neu gebaut. Und du kannst es wieder umbauen, indem du einfach sagst, was du willst.**

### [⬇ App herunterladen](https://github.com/Julianvnch/OpenDroidDash/releases/latest)

[English](README.md) · [Umbauen](REMAKE.md) · [Eigene Werte](PERSONALIZE.md) · [Installieren](docs/INSTALLATION.md) · [Anleitung](docs/MANUAL.md)

![Die Startseite vor und nach dem Satz „Alles in warmem Weiß und Messing, wie ein Armaturenbrett aus den Sechzigern.“](docs/images/before-after.de.webp)

Ein Wunsch, zwei Entwürfe zur Auswahl, und die App sieht anders aus. Dieses Aussehen kannst du ausprobieren: [Designs](designs/README.md).

## Was ist das?

Viele ältere Autos sind noch gut, nur ihr Radio stammt aus einer anderen Zeit: kein CarPlay, keine Karte, ein winziges Display.
Deshalb gibt es für viele Modelle Nachrüstgeräte. Das sind Android-Tablets in der Form des Originalradios. Altes Radio raus, neues
rein, und das Auto hat einen Touchscreen mit CarPlay und Android Auto.

Die Technik ist meistens in Ordnung. Die mitgelieferte Oberfläche oft nicht.

OpenDroidDash ersetzt diese Oberfläche: Startseite, Radio, Musik, Telefon, Karte, Fahrten. Entstanden ist es, indem jemand einer
KI, [Claude](https://claude.com/claude-code), beschrieben hat, was der Bildschirm können soll. Hier liegt alles offen, damit du
dasselbe tun kannst: so übernehmen, eine Kleinigkeit ändern oder alles neu gestalten lassen.

![Ein Auto-Tablet mit Tempo, Tempolimit, Straße, silbernem Tesla Model 3 und dem Radiosender WDR 2](docs/images/home.webp)

![Drei Schritte: sagen, was du willst, KI baut die App um, installieren und losfahren](docs/images/how.de.webp)

Programmieren musst du dafür nicht.

## Für welche Geräte und Autos passt es?

Entscheidend ist das Tablet, nicht das Auto. Dasselbe Tablet wird unter vielen Marken verkauft, jeweils mit einem Rahmen fürs Auto.

### Unterstützte Geräte

| Gerät | Stand |
|---|---|
| **AWESAFE PX9 Pro** (MT8163) | ✅ Läuft. Auf diesem Gerät ist OpenDroidDash entstanden |
| **Junsun V1 PRO.C** (MT8163) | Gleiche Plattform, sogar dieselbe Version der Radio-App |
| **Junsun V1 Pro** (MT8163) | Gleiche Plattform. Unter dem Namen gibt es auch Geräte mit anderem Chip |
| **ESSGOO** mit Build-Nummer `AJ_…` | Gleiche Plattform |
| **Geräte ohne Marke** mit MT8163 und `AJ_…` | Gleiche Plattform |
| **Junsun V1 Plus** (UIS8581A) | Anderer Chip, verwandte Apps für Radio und Telefon. Unsere Radioseite nur bis Firmware vom November 2025 |

Ausprobiert ist bisher nur das AWESAFE. Die anderen sind laut Berichten ihrer Besitzer genauso aufgebaut, deshalb haben dort auch
die Radio- und die Telefonseite gute Chancen. Ist die Radio-App eines Geräts neuer als die uns bekannten, öffnet OpenDroidDash
diese App statt der eigenen Radioseite. Wenn du eins hast, [schreib bitte, wie es lief](https://github.com/Julianvnch/OpenDroidDash/issues/new?template=problem.md).

**Gehört deins dazu?** Öffne die Android-Einstellungen des Geräts und dort die Seite über das Gerät. Es passt, wenn als Plattform
`MT8163` steht, die Build-Nummer mit `AJ_` beginnt und die MCU-Version mit `CVD1810-WJ`. Beim V1 Plus stehen dort andere Werte. Quellen und Einzelheiten:
[HARDWARE.md](docs/HARDWARE.md).

### Andere Geräte, nach Auto

Jedes Gerät mit **echtem Android ab 5.0**, Bildschirm im Querformat und GPS sollte funktionieren. Radio und Telefon öffnen dann
meistens die mitgelieferten Apps. Einige Beispiele, die das laut Hersteller erfüllen:

| Auto | Beispielgerät | Android | Bildschirm |
|---|---|---|---|
| VW Golf 5 und 6, Passat B6 und B7, Polo 5, Touran, Tiguan, einige Skoda und Seat | [XTRONS PX74MTVGS](https://xtrons.com/product/volkswagen-seat-skoda-android-14-octa-core-4gb-ram-64gb-rom-global-4g-lte-solution-px74mtvgs/) | 14 | 1280 × 720 |
| BMW 3er E90 bis E93 | [Eonon GA9465B](https://www.eonon.com/Android-Car-GPS/Vehicle-Specific-GPS/Eonon-BMW-E90-E91-E92-E93-Android-10-Car-Stereo-9-Inch-IPS-Full-Touchscreen-Car-GPS-Navigation-Head-Unit-with-Built-in-Apple-Car-Auto-Play-DSP.html) | 10 | 1024 × 600 |
| BMW 5er E39 | [XTRONS IDS7039BL](https://xtrons.com/product/bmw-e39-android-15-octa-core-64gb-rom-ips-screen-carplay-android-auto-ids7039bl/) | 15 | 1024 × 600 |
| Mercedes A-Klasse W169, B-Klasse W245, Vito und Viano W639, Sprinter W906 | [XTRONS IMHP94M245](https://xtrons.co.uk/product/xtrons-9-android-14-car-stereo-for-mercedes-benz-volkswagen-crafter-8-core-8gb-ram-128gb-ssd-wireless-carplay-android-auto-dual-bluetooth-inclinometer-imhp94m245/) | 14 | 1280 × 720 |
| Fiat 500 (2007 bis 2015) | [XTRONS IQ7450FLCP](https://xtrons.com/product/fiat-500-qualcomm-665-android-14-octa-core-8gb-ram-256gb-rom-hdmi-output-iq7450flcp/) | 14 | 1024 × 600 |
| Mazda 3 (2004 bis 2009) | [Eonon GA9451B](https://www.eonon.com/Android-Car-GPS/Vehicle-Specific-GPS/Eonon-Mazda-3-Android-10-Car-Stereo-9-Inch-IPS-Full-Touchscreen-Car-GPS-Navigation-Radio-with-Built-in-CarPlay-and-DSP.html) | 10 | 1024 × 600 |
| Toyota RAV4 (2007 bis 2011) | [Dasaita 8″](https://www.dasaita.com/products/dasaita-8-inch-car-stereo-for-toyota-rav4-2007-2011-lhd-8gb-128gb) | 13 | 1280 × 720 |
| Autos mit genormtem Doppel-DIN-Schacht | [ATOTO S8 9″](https://www.atotodirect.com/products/atoto-s8-android-double-din-car-stereo) | 13 | 1280 × 800 |

**Aus dieser zweiten Liste ist noch kein Gerät getestet.** Es sind Beispiele, keine Kaufempfehlungen. Ob ein Gerät zu Baujahr und
Ausstattung deines Autos passt, klärst du am besten mit dem Händler.

Es läuft **nicht** auf

- CarPlay-Radios mit Linux statt Android. Sie sehen gleich aus, können aber keine Android-Apps installieren. Achte vor dem Kauf auf das
  Betriebssystem.
- dem Bildschirm, den der Autohersteller eingebaut hat. Der Tesla auf den Bildern ist nur ein Bild, in einem Tesla läuft die App
  nicht.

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

Du hast ein eigenes Aussehen gebaut? [Zeig es hier](designs/README.md#add-yours).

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

1. [Lade die APK herunter](https://github.com/Julianvnch/OpenDroidDash/releases/latest) oder baue deine eigene Version, siehe unten.
2. Kopiere sie auf einen USB-Stick und öffne sie auf dem Auto-Tablet.
3. Die App startet mit der Karte einer erfundenen Insel. Für deine Gegend [lädst du eine Karte](#die-karte-deiner-gegend).

[INSTALLATION.md](docs/INSTALLATION.md) erklärt jeden Schritt und den Weg zurück.

- **Du riskierst wenig.** Es ist zuerst eine normale App. Das Original bleibt installiert, und du entscheidest, wann du umstellst.
- **Es macht notfalls Platz.** Nach drei Abstürzen in zwei Minuten zieht es sich selbst zurück.
- **Es lässt das Auto in Ruhe.** Kein Root, keine Firmware, kein Zugriff auf den CAN-Bus.
- **Deine Daten bleiben bei dir.** Die App darf gar nicht ins Internet. Kein Konto, keine Werbung.

### Die Karte deiner Gegend

Ein Rechner mit Java 17 baut sie aus OpenStreetMap. Es geht jedes Gebiet von [download.geofabrik.de](https://download.geofabrik.de):

```bash
scripts/map.sh europe/germany/bremen
```

Kopiere die Datei `personal/assets/strassen.bin` auf einen USB-Stick, stecke ihn ins Auto-Tablet und tippe auf
**Einstellungen > Karte > Karte vom USB-Stick**. Die App musst du dafür nicht neu bauen. Außerhalb Deutschlands können Stadtteile
fehlen, und Limits in mph bleiben leer.

### Deine eigene Version

```bash
source scripts/env.sh && ./gradlew :app:assembleRelease
```

Heraus kommt `app/build/outputs/apk/release/app-release.apk`. Dein Rechner signiert sie mit seinem eigenen Schlüssel, und Android
nimmt Updates nur mit demselben Schlüssel an. Hebe deshalb die Datei `~/.android/debug.keystore` auf. Ist die heruntergeladene App
schon installiert, sichere auf einen USB-Stick, deinstalliere sie und installiere dann deine.

## Wie weit es ist

Es ist aus einer privaten Version entstanden, die in einem Auto läuft, auf einem Gerät mit Android 9 und 1280 × 720 Pixeln.
Diese öffentliche Version ist bisher im Emulator getestet. Berichte aus anderen Autos helfen sehr. Es fehlen noch Meilen und Gallonen, eine Anordnung für Rechtslenker und
Hochformat.

Wenn dir die Idee gefällt, hilft ein Stern anderen, sie zu finden.

Tempo und Limit sind eine Hilfe. Es gelten die Schilder und dein Tacho.

## Lizenzen

Code, Symbole und die fünf gezeichneten Autos: [MIT](LICENSE). Das Tesla Model 3 beruht auf einem
[Foto von Vauxford](https://commons.wikimedia.org/wiki/File:2019_Tesla_Model_3_Performance_AWD_Front.jpg), bearbeitet,
[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Die Senderlogos sind Marken des WDR und fallen nicht unter die
MIT-Lizenz. Alles im Einzelnen: [CREDITS.md](CREDITS.md).

OpenDroidDash gehört nicht zu Tesla, dem WDR, Apple oder einem anderen Hersteller von Autos, Auto-Tablets oder Telefonen.
