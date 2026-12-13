# Product rules

Users: non-technical people. Main job: open, tap record, done.

## Core flow
1. App opens straight on the camera (after first login).
2. Choose length: 3s, 5s, 2 min. Choose back/front camera and flash.
3. Record. It stops by itself at the limit; tapping the shutter stops earlier.
4. Preview plays automatically in a loop. Controls: pause/play, mute/unmute, save to gallery, cancel (X), tick.
5. Tick saves the clip for today's vlog and returns to camera. X deletes it and returns to camera.
6. **Make vlog** joins today's clips in recorded order. Original video and audio, no music, no transitions, no filters, only the time and date labels.
7. Vlog screen: play, Save to gallery, Share with friends.
8. Share sends it to all accepted friends in one tap (a confirm sheet lists their names).

## Day and retention
- A day is the phone's local calendar date; a clip belongs to the date it started.
- At 23:45, if today has clips and no vlog, make it automatically. If that did not run, do it at next app open. Never auto-share.
- New clips after a vlog was made: button becomes "Remake vlog", which replaces it and updates the shared copy if already shared.
- Raw clips are deleted 24 hours after recording, **only after** a vlog containing them was created and verified playable. If none exists, create it first. Never lose a clip.
- Vlogs are kept forever in app storage, plus a cloud copy if shared.

## Friends and accounts
- Sign up and log in with username + password only. Username: 3-20 chars, a-z 0-9 _ . Password: minimum 6, no other rules. No email, no phone.
- Stay logged in. No password reset; say so on the signup screen.
- Add friend by exact username only (never anyone's password). The other person accepts or declines.

## Small essentials only
Delete a clip from Today before making the vlog; remove friend; log out. Nothing else.

---
**Every task:** use the browser whenever needed (rule in 00), then commit and push to https://github.com/Pashvinder/usloop.git.
