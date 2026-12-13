# USLOOP Architecture & Engineering Decisions

## 1. Stack & Versions
- **Language / UI:** Kotlin + Jetpack Compose (Material 3), minSdk 26, compileSdk/targetSdk 36 (Android 16, installed locally).
- **Camera:** CameraX `1.7.0` (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-video`, `camera-view`, `camera-compose`).
- **Video Engine:** AndroidX Media3 `1.11.1` (`media3-transformer`, `media3-effect`, `media3-exoplayer`, `media3-common`, `media3-ui`).
- **Local Storage:** Room `2.8.5` with KSP + DataStore/SharedPreferences for lightweight preferences (last clip length, reminder hours, reminder toggle, last social check timestamp).
- **Background Work:** WorkManager `2.12.0` + inexact `AlarmManager` (`setAndAllowWhileIdle` / `setInexactRepeating`, no `SCHEDULE_EXACT_ALARM` permission needed).
- **Backend:** `supabase-kt` `3.9.0` (`auth-kt`, `postgrest-kt`, `storage-kt`, `realtime-kt`) with Ktor `3.x` (`ktor-client-okhttp` for both REST and WebSockets).
- **Secrets:** `SUPABASE_URL` and `SUPABASE_ANON_KEY` are read from `local.properties` (never committed) into `BuildConfig`.

## 2. Product & Design Choices
- **Theme:** Uses the exact `02_DESIGN.md` palette (`paper #FFFDF8`, `ink #2F2B28`, `peach #FFC9B5`, `mint #BFE6D0`, `sky #BFDDF5`, `butter #FFE8A3`, `rose #F4A6A6`), bundled `Patrick Hand` and `Nunito` fonts, flat 2dp ink outlines, hand-drawn button shapes, no shadows.
- **Reminders & WhatsApp:**
  - Owner requested hourly reminders to record/make the vlog and asked for free WhatsApp messaging if possible.
  - Automated background WhatsApp messaging requires Meta WhatsApp Business Cloud API (business verification, dedicated phone number, template approval, and paid template conversations) or unauthorized automation, which violates the "no paid service" rule. Therefore, USLOOP delivers reliable **local Android notifications** (hourly during configured active hours, default 09:00-22:00, plus the 06_NOTIFICATIONS cadence: +1h, +20m, +20m max 3/hour, and 21:30 "Make today's vlog").
- **Auto-vlog & Retention:**
  - Inexact alarm + WorkManager check at 23:45 (and fallback on app launch) creates a vlog for any prior/current day with saved clips and no vlog yet. Never auto-shares.
  - Raw clip cleanup runs only for clips older than 24 hours that belong to a verified playable vlog (`vlogExistsAndPlayable`) for that `vlogDate`.
- **Signing:** Uses the machine's standard Android debug keystore (`~/.android/debug.keystore`) so subsequent APK builds install cleanly over previous versions without committing keystores to Git.
