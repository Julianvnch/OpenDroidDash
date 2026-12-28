# Designs

Complete looks that came out of one wish. Each one is a patch on top of the normal app, so you can try it and take it back.

## 1960s

> /remake Everything in warm white and brass, like a 1960s dashboard

![Home screen with a round brass speedometer on cream, radio, map and trip page in the same style](1960s.webp)

A real run of [`/remake`](../REMAKE.md): two drafts, one picked, then new colours for the whole app and a round speedometer
instead of the large number. Home screen, map, radio, settings, app list and trips were checked in the emulator. The stopwatch and
the radio views with a dial keep their dark faces.

Try it on your computer:

```bash
git apply designs/1960s.patch && scripts/try.sh
```

Take it back:

```bash
git apply -R designs/1960s.patch
```

## Add yours

Post a screenshot and your wish in an [issue](https://github.com/Julianvnch/OpenDroidDash/issues), or open a pull request with

- `designs/NAME.patch`, made with `git diff --binary main -- app > designs/NAME.patch`
- `designs/NAME.webp`, a screenshot on Null Island without your number plate or town
- a paragraph like the one above, with the wish in your own words

Use only pictures, logos and fonts that you may pass on.
