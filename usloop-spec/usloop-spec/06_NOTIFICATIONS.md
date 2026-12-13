# Notifications

## Record reminders (local, work offline)
- Active hours 9:00 to 22:00. Settings: on/off and these hours.
- 1 hour after the last saved clip: "Time for a clip. What are you up to?"
- Not recorded 20 minutes later: "You skipped recording."
- Still nothing 20 minutes after that: "You missed this one. Your vlog has a gap."
- Then wait for the next hour. Maximum 3 per hour. Saving a clip cancels pending ones.
- 21:30: "Make today's vlog" if clips exist.
- Tapping opens the camera (or Today). Reschedule after reboot. Use inexact alarms (no exact-alarm permission).

## Social
Chat, friend requests and shared vlogs update live while the app is open. In background, check every 15 minutes with WorkManager and notify. No Firebase push in this version; do not claim instant delivery.

---
**Every task:** use the browser whenever needed (rule in 00), then commit and push to https://github.com/Pashvinder/usloop.git.
