# Team, build, QA

Act as these roles in turn: **Lead** (plan, DECISIONS.md), **Designer** (02, 03), **Android engineer** (04, 06), **Backend engineer** (05), **QA** (below; try to break it).

## Build
- Set up toolchain, run `./gradlew assembleDebug`, copy to `release/USLOOP.apk`.
- Keep the same debug keystore so later updates install over the old app.

## Checklist (fix every failure)
1. Fresh install, signup, login, app restart keeps login.
2. 3s, 5s, 2 min on both cameras, flash on both.
3. X discards; tick saves; mute and pause work.
4. 10 mixed clips make one vlog: correct order, sound in sync, upright, correct time and date on each.
5. One clip only also works. Offline works.
6. Clip cleanup never deletes a clip that is not in a verified vlog (unit test this).
7. Two accounts: request, accept, share, chat, calendar, save friend's vlog to gallery.
8. A third non-friend account cannot read anything of theirs.
9. A 10 minute vlog uploads in parts and plays.
10. Reminders fire and stop after a clip is saved.

Use an emulator if no phone is connected, and list in your final report what still needs a real phone.

---
**Every task:** use the browser whenever needed (rule in 00), then commit and push to https://github.com/Pashvinder/usloop.git.
