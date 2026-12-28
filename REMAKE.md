# Rebuild it with AI

The app you see is one possible result. It was built by describing screens to Claude in plain words, and you can go on from
here or turn it into something else entirely. You do not need to write code. You need a wish and a bit of patience.

## In Claude Code

```
/remake The home screen should look like the cockpit of an old airliner
```

Claude first shows you drafts as pictures. Only when you have picked one does it change the app, then it builds, tests and
shows you the result in an emulator. Everything happens on a branch of its own, so the version you have now stays safe.

## With another assistant

It has to be able to edit files and run commands. Copy this prompt and put your wish at the end.

```text
This is OpenDroidDash, an Android dashboard for car tablets. I want to rebuild it.

Rules
- Read CLAUDE.md first and follow its rules. Talk to me in my language and without jargon.
- Work on a new Git branch. Do not touch personal/.
- Driving comes first: readable at a glance, large targets, nothing that moves without a reason.
- Do not touch firmware, root, MCU or CAN bus. The original launcher has to stay reachable.
- Do not take over logos, fonts or pictures without a license that allows it.

How
1. Look at docs/images and the code my wish is about. Ask me at most three questions, only about things you cannot decide.
2. For anything visible: make two or three clearly different drafts at 1280 x 720 before you change code. Show them to me and
   let me choose.
3. Build the chosen one with real data and all states: no GPS, no music, radio off, night, long street names, German and
   English texts.
4. Run ./gradlew :app:assembleRelease :app:testDebugUnitTest :app:lintRelease and fix what fails.
5. Start scripts/try.sh and scripts/drive.py, look at the result yourself and correct what looks wrong. Then show me the
   screenshots.
6. Tell me where the APK is, what changed and what only the real car tablet can show.

My wish:
```

## Wishes to start with

| You want | You say |
|---|---|
| A new look | "Everything in warm white and brass, like a 1960s dashboard." ([result](designs/README.md)) |
| Another home screen | "Only the speed, as large as possible. Everything else one swipe away." |
| A page of your own | "A page for road trips: next fuel stop, kilometres today, time until dinner." |
| A new radio view | "A radio view that looks like a tape deck." |
| Your car | "Here is a photo of my car. Do the same with it as with the Model 3." |
| Less | "My parents will use this. Three buttons, nothing else." |
| Another language | "Everything in French." |
| Your car tablet | "Radio and phone do nothing on mine. Here is the diagnostic report." |

Photos of the screen you have now, or a sketch on paper, help more than a long description.

## What AI cannot do for you

- **Try it in the car.** Radio, Bluetooth and GPS behave differently on every car tablet. Test while parked.
- **Know your hardware.** Settings > System > Diagnostics > Save report gives it the facts, see
  [HARDWARE.md](docs/HARDWARE.md).
- **Be right every time.** Install the new version as a normal app first and set it as home screen only when it works. After
  three crashes in two minutes it steps back on its own.
