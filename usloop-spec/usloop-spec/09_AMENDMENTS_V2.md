# New Amendments (V2)

## 1. Performance, Caching & Instant Navigation Overhaul (Fix App Sluggishness)
- Root-cause audit & fix: Eliminate blocking network calls on tab switches, screen mounts, and chat opens.
- Local-first caching layer: Cache user profile, friend list, nicknames, chat threads, recent messages, vlog metadata, and thumbnails locally (Room + in-memory cache). Render cached data instantaneously on screen open (0ms perceived load), then sync diffs silently in the background via Supabase Realtime / delta queries.
- Keep main tabs alive: Keep the bottom navigation tabs mounted in memory so switching tabs never re-fetches data or re-initializes camera/UI state.
- Smooth horizontal swipe navigation: Support fluid horizontal swipe gestures across the main bottom tabs (syncing seamlessly with the bottom tab bar indicator), while disabling swipe-tab conflict when interacting with horizontal calendars, sliders, or video scrubbers.
- Chat speed & optimistic UI: Messages must appear immediately on send (optimistic insert with subtle sending/sent state) while uploading in the background. Paginate older messages (load latest 30 instantly, fetch older on scroll up). Preload media thumbnails asynchronously with memory/disk image caching.

## 2. Cute Theme-Based Loader
- Replace every default circular spinner/loader across the entire app with a custom, lightweight, theme-aware hand-drawn doodle loader matching USLOOP's pastel + doodle aesthetic, adapting automatically to both Light (`#FFFDF8` / `#2F2B28`) and Dark (`#1F1D1B` / `#F5F0E8`) modes.

## 3. Instagram-Style Boomerang Mode on Camera
- Add a Boomerang mode toggle on the camera screen alongside the existing clip duration modes (`3s`, `5s`, `2 min`, `Boomerang`).
- Capture a short burst (~1.5 to 2 seconds) and automatically process it locally into a smooth, seamless forward-then-reverse looping clip (3x loop cycle).
- Allow previewing, saving as a daily clip (with lower-left timestamp and lower-right date stamp), and including it chronologically when compiling the daily vlog.

## 4. Hourly Cute Reminder Notification System (53+ Variants)
- Schedule reliable hourly notifications during active waking hours (default 9:00 AM to 10:00 PM) using WorkManager + AlarmManager with Android 13+ notification permission handling and a toggle/quiet-hours control in settings.
- Personalize every notification dynamically using the user's real username (`{user}`) and formatted current hour (`{time}`, e.g. `6 PM`).
- Randomly pick from a built-in pool of 53+ warm, cute, non-repetitive message templates (avoiding repeating the last 5 sent messages).

## 5. Top "Total Clips" Badge Interactive Drawer/Screen with Date Bifurcation
- Make the top "Total Clips" badge on the camera screen interactive (tappable).
- Tapping it opens a clean, theme-consistent "Saved Clips" view showing all uncompiled/saved clips for today and any older uncompiled clips from previous days, bifurcated by date banners (e.g., "Today · Dec 13", "Yesterday · Dec 12") with newest date group on top and clips ordered chronologically inside each day. Allow playing, deleting, or jumping straight to "Make Vlog" for a day's clips.

## 6. Profile Date Filter with Native Visual Calendar Picker (No Manual Typing)
- In the Profile screen's vlog filter bar (All / Specific Date / From–To Range), replace manual text date inputs with an interactive, theme-styled visual calendar picker modal/sheet.

## 7. Profile-Specific Vlog Calendar (Own Calendar vs. Friend's Calendar)
- When viewing **My Profile ("Me" tab)**: the Vlog Calendar displays **my own** vlogs with circular low-opacity thumbnails behind each date I made a vlog.
- When viewing a **Friend's Profile**: the Vlog Calendar displays **that friend's** vlogs (specifically the vlogs they shared with me), never my own vlogs.
- Tapping any populated date on a profile's Vlog Calendar opens/plays that profile's vlog for that date.

## 8. In-Video Tap-to-Play/Pause & Corner Mute Toggle During Final Vlog Preview/Creation
- On the "Make Vlog" preview/compilation screen (and vlog player), remove the separate bottom play/pause button bar.
- Allow the user to **tap directly anywhere on the video surface** to toggle Play / Pause (with brief center play/pause icon fade feedback).
- Place a compact **Mute / Unmute toggle icon button** directly overlaid in the **lower-right corner** of the video frame itself.
