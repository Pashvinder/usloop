# Screens

Bottom tab bar, 3 tabs: **Camera | Today | Friends**. Tabs hide during recording and preview.

## Sign up / Log in
Username, password (show/hide), one button, link to switch. Then ask camera, microphone, notification permission, each with one plain sentence why. If denied, show a button to open settings.

## Camera
- Full-screen viewfinder, portrait only.
- Top: flash toggle (back = torch, front = white screen border at max brightness), flip camera.
- Above shutter: chips 3s / 5s / 2 min (remember last choice, default 5s).
- Big shutter. While recording: ring progress + time left. Chips and flip disabled.
- Small counter: "4 clips today".

## Preview
Looping playback. Bottom row: mute/unmute, pause/play, save to gallery. The shutter position now holds a mint **tick**; X on its left. Android back = X, with "Discard this clip?" confirm.

## Today
Clip thumbnails in recorded order with time and length; tap to play, long press to delete. Large **Make vlog** button. While building: progress bar with percent, "Keep the app open". Cancel allowed. Once made: player, **Save to gallery**, **Share with friends**.

## Friends
Top: add by username; pending requests with Accept / Decline. List of friends with last message and unread dot. Below: "My vlogs" opens my own calendar. Gear icon: log out.

## Chat (per friend)
Two sub-tabs: **Chat | Calendar**.
- Chat: text messages, live. A shared vlog appears as a thumbnail card; tap to play; "Reply" quotes it.
- Calendar: month grid with arrows. A day with a vlog shows a **circular thumbnail behind the date number at about 35% opacity**; the number stays fully readable. Shows both people's vlogs; if both posted, split the circle in two halves. Tap a day to choose and play.
- Vlog player: play/pause, mute, seek, Reply, Save to gallery.

Every list has loading, empty, offline and retry states. Recording and making vlogs work fully offline; uploads queue and retry.

---
**Every task:** use the browser whenever needed (rule in 00), then commit and push to https://github.com/Pashvinder/usloop.git.
