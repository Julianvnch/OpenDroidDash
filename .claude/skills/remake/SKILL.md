---
name: remake
description: Rebuild the OpenDroidDash app itself for the user - a new look, home screen, page, radio view, language, another car as main picture or support for another car tablet. Use when someone wants to change how the dashboard looks or works, beyond the values in personal/.
---

# Rebuild OpenDroidDash

1. Read `REMAKE.md` in the root of the repository. The prompt in it ("This is OpenDroidDash … I want to rebuild it.") is your
   task, including its rules and its order. The text passed along with the command is the wish. Without one, ask for it and
   offer three ideas from the table.
2. If the wish is only about values (plate, colour, stations, town), use the skill `personalize` instead.
3. Drafts: plain HTML files outside the repository, 1280 × 720, with the font from `app/src/main/assets/fonts` and realistic
   content. Make them differ in the idea, not only in the colour.
4. A completely new look starts in `res/values/colors.xml`, `res/values/dimens.xml`, `res/values/styles.xml` and `ui/`. All
   pages follow from there, because everything drawn takes its colours from `ui/Palette`. A light look also needs
   `Theme.Material.Light.NoActionBar` as parent in `styles.xml`, a new default accent in `ui/Look` with its name in both languages,
   and no choice between "Studio" and "Black" in the settings. `designs/1960s.patch` shows all of it. Dials with a face of their
   own (`radio/GaugeView`, `radio/GlassScaleView`, `sport/DialView`) stay dark until you redraw them. A new radio view is a new entry in `radio/RadioStyle` with its own layout.
5. Another car as main picture: copy `scripts/model3`, measure the outlines in the new photo, add it to `car/BodyShape`. Check
   the license of the photo and add it to `CREDITS.md`.

Before you finish, check:

- Build, unit tests and lint pass, and you have looked at every changed page in the emulator.
- `git status --short` shows nothing below `personal/`.
- Tell the user openly what you could not check, above all everything that only the real car tablet can show.
