# Make it yours

This page is about your values: car, plate, colours, stations, map. To change the app itself, a new look or a new page, see
[REMAKE.md](REMAKE.md).

Everything personal lives in the folder `personal/`. The build lays it over the app, and Git ignores it. Nothing in there
is ever committed.

```
personal/
  res/values/personal.xml          name, car, plate, colours, town, stations
  res/drawable-nodpi/              your own logos and car photo
  assets/strassen.bin              road map of your region
```

## The easy way: Claude

In [Claude Code](https://claude.com/claude-code) type `/personalize`. With another assistant that can edit files and run
commands, copy this prompt. Fill in what you like at the end, or leave it empty and answer its questions.

```text
This is OpenDroidDash, an Android dashboard for car tablets. Make it mine.

Rules
- Read CLAUDE.md and PERSONALIZE.md first.
- Put everything personal into personal/ and nowhere else. Do not edit app/src/main for it.
- personal/ stays out of Git: never commit it, never copy its contents into other files, issues or commit messages.
- Talk to me in my language. Ask about three things at a time and suggest a default for each. I may skip anything.
- Only use logos and photos that I give you. Do not download brand logos.

Ask me about
1. Name of the app and the name of my car
2. My car: the Tesla Model 3 that comes with it, a neutral shape (hatch, city, sedan, suv, van) or a photo of mine, and the
   colour
3. Number plate and country
4. Greeting at start, accent colour, currency
5. Region for the offline map and the town for "My roads"
6. Radio stations in my order: frequency, name, colour, logo if I have one
7. Head unit: model, Android version, screen size, and the diagnostic report from OpenDroidDash if I have it

Then
1. Copy app/src/main/res/values/personal.xml to personal/res/values/personal.xml and fill it in.
2. Photo of my car: check that the background is transparent. If not, tell me how to cut it out. Find the corners of the
   plate and the headlights in the picture and run scripts/PhotoCar.java. If I want to repaint it in the app, follow
   scripts/model3 instead: measure the outlines of my car and make its own paint mask.
3. Region: pick the smallest matching area on download.geofabrik.de, tell me its size and ask before downloading. Then run
   scripts/map.sh. Look up the centre and the width of my town for personal_city_area.
4. Stations: check that the frequencies are plausible (87.5 to 108 MHz) and ask if two look alike. Do not guess
   frequencies. Put my logos into personal/res/drawable-nodpi. The file names start with logo_ and use lower case
   letters, digits and _ only.
5. Head unit: if the report shows another radio, CarPlay or Bluetooth app than OpenDroidDash knows, tell me what works and what
   does not. Never suggest changes to firmware, MCU or CAN bus.
6. Build with ./gradlew :app:assembleRelease :app:testDebugUnitTest and fix what fails.
7. If an emulator is available, start scripts/try.sh and check the home screen, settings and radio.
8. Show me "git status" to prove that nothing personal would be committed. Tell me where the APK is and how to install it,
   following docs/INSTALLATION.md.

What I already know
- App name, car name:
- Shape and colour, or path to a photo:
- Plate and country:
- Greeting, accent colour, currency:
- Region and town:
- Stations:
- Head unit:
```

Wishes beyond this list are fine too: "a seventh radio view that looks like a tape deck", "show the outside temperature
from my OBD dongle", "French texts". Those change the app itself. Commit them if you want to share them.

## By hand

```bash
mkdir -p personal/res/values personal/res/drawable-nodpi personal/assets
cp app/src/main/res/values/personal.xml personal/res/values/
```

Then edit `personal/res/values/personal.xml`. Lines you delete keep their default.

| Entry | Example | Meaning |
|---|---|---|
| `app_name` | `OpenDroidDash` | Name of the app, also on the plate as long as none is set |
| `personal_car_name` | `Betty` | Title of the car tab |
| `personal_car_shape` | `suv` | `model3`, `hatch`, `city`, `sedan`, `suv`, `van` |
| `personal_car_color` | `blue` | `silver`, `white`, `grey`, `black`, `red`, `blue`, `yellow`, `green` |
| `personal_plate` | `AB\|CD\|123` | Three parts. Other countries: up to four letters or digits each |
| `personal_plate_country` | `D` | Letters in the blue band, empty for none |
| `personal_greeting` | `Hello, Captain` | Shown for a second at start |
| `personal_accent` | `volt` | `white`, `blue`, `red`, `green`, `volt` |
| `personal_city` | `Springfield` | Town for "My roads", spelled as in OpenStreetMap |
| `personal_city_area` | `50.10\|8.60\|18` | Its centre and the kilometres to show |
| `personal_currency` | `€` | Fuel log |
| `personal_stations` | `98.3 \| Loop Radio \| #FF5C73` | One line per station, see below |

The five WDR stations in the app are an example. Your own list replaces them.

Shape, colour, plate, accent and stations can also be changed in the app. What you choose there wins.

### Stations

```xml
<string-array name="personal_stations" translatable="false">
    <item>98.3, 97.6 | Loop Radio | #FF5C73</item>
    <item>103.5 | Harbour Jazz | #4CD07D | logo_harbour</item>
</string-array>
```

Frequencies in MHz, name, colour of the light, and optionally a picture: `logo_harbour` is the file
`personal/res/drawable-nodpi/logo_harbour.png` (or `.webp`). The name has to start with `logo_`, otherwise the build
removes the file as unused. Without a picture OpenDroidDash sets the name in type. A transparent
picture about 400 pixels wide looks best. Station logos are trademarks. Using them in your own car is one thing, publishing
them is another.

### Map of your region

```bash
scripts/map.sh europe/germany/bremen
```

The argument is any area from [download.geofabrik.de](https://download.geofabrik.de). The script downloads it, checks it and
writes `personal/assets/strassen.bin`. The next build contains it. Or copy the file to a USB stick and load it in the app under
Settings > Map, then it takes precedence over the map in the build. The converter was written with Germany in mind. Elsewhere, streets and signposted
limits in km/h work; districts may be missing, and limits in mph stay empty.

### A photo of your car

Cut the car out so that the background is transparent, then:

```bash
java scripts/PhotoCar.java car.png hatch
```

Add `plate=x,y,x,y,x,y,x,y` (corners from the upper left, clockwise) to have OpenDroidDash draw your plate on it, and
`lights=x,y,x,y` for the headlights in the greeting. Set `personal_car_shape` to the same shape. The photo keeps its own
paint, the colour buttons have no effect on it.

The Model 3 in the app shows what is possible beyond that: calm studio light, dark windows and eight paints from one daylight
photo. [`scripts/model3`](scripts/model3/build.sh) does it. For another car, let Claude measure the outlines in `shapes.js` anew.

### Languages

The app follows the language of the device: English, or German. For another one, copy `app/src/main/res/values/strings*.xml`
to `values-xx/` and translate. That is a welcome pull request.
