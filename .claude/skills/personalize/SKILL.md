---
name: personalize
description: Personalise OpenDroidDash for the user - car shape, photo, colour, number plate, greeting, accent, offline map region, town, radio stations and logos, head unit. Use when someone wants to make the dashboard their own, set up personal/, or change any of these values.
---

# Personalise OpenDroidDash

1. Read `PERSONALIZE.md` in the root of the repository. The prompt in it ("This is OpenDroidDash … Make it mine.") is your task,
   including its rules. The section "By hand" describes every value.
2. If `personal/` already exists, read `personal/res/values/personal.xml` first and only ask about what the user wants to
   change. Keep everything else.
3. Work through the prompt. Values the user passed along with the command count as answers.

Before you finish, check:

- `git status --short` shows nothing below `personal/`, and `git check-ignore personal` prints `personal`.
- The build and the unit tests pass. The tests use the demo map in `app/src/main/assets`, not the one in `personal/`.
- Tell the user openly what you could not check, above all everything that only the real head unit can show.
