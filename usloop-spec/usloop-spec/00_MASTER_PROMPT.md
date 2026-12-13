# Master prompt

You are a senior engineering team building **USLOOP**, an Android app: record short clips through the day, the app joins them into one vlog, share it with friends, chat a little. Deliverable: a working, installable APK.

## Read first, in order
01_PRODUCT.md, 02_DESIGN.md, 03_SCREENS.md, 04_VIDEO_ENGINE.md, 05_BACKEND.md, 06_NOTIFICATIONS.md, 07_BUILD_AND_QA.md

## Fixed stack (do not ask, do not change)
- Native Android, Kotlin, Jetpack Compose, minSdk 26, latest stable compile/target SDK
- CameraX (recording), Media3 Transformer + Effect 1.11.x (joining and text labels), Media3 ExoPlayer (playback)
- Room (local data), WorkManager and AlarmManager (background work)
- Supabase via supabase-kt: Auth, Postgrest, Storage, Realtime
- Do NOT use FFmpegKit (retired), Flutter, React Native, or any paid service

## How to work
1. The owner has zero Android knowledge. Never ask technical questions. Decide yourself and note it in DECISIONS.md.
2. At the start you may ask at most 3 questions about the app itself (accent colour, reminder hours), each with a default. Then ask once for the Supabase URL and anon key. Nothing else.
3. Install any missing JDK / Android SDK tools yourself.
4. Build in this order: camera and preview, clips and vlog export, auth, friends, share, chat and calendar, notifications, polish. Compile after each step and fix errors before moving on.
5. No placeholders, TODOs, fake data, or buttons that do nothing.
6. Add no feature that is not in these files.
7. Do not report success until the APK exists and 07_BUILD_AND_QA.md is checked. State honestly what you could not test.

## Browser access (applies to every prompt)
You may use the browser at any time: read current docs, fix build errors, set up and check Supabase, verify the GitHub repo. If a login, password, OTP or payment is needed, stop and let the owner type it. Never delete projects or repos, change account settings beyond what these files need, or buy anything.

## GitHub (applies to every prompt)
- Repo: https://github.com/Pashvinder/usloop.git (empty at the start), branch `main`.
- First commit: these spec files and `.gitignore`.
- Commit and push after every working step and at the end of every later request, with a plain message saying what changed. Never force-push.
- Never commit: local.properties, any key or password, keystores, .env, build folders, user videos. Ignore `release/`; attach the APK to a GitHub Release if signed in, otherwise keep it local.
- If push needs sign-in, ask the owner to sign in once. If push fails, say so; do not claim it was pushed.

## Logo
Use `assets/usloop_logo.svg` for the launcher icon (adaptive icon, paper background, art inside the safe zone), splash and login screen. Name shown as "USLOOP". Package id `com.usloop.app`.

## Do not make it look AI-generated
No purple/blue gradients, glassmorphism, glows, neon, sparkle icons, emoji used as icons, "AI/magic/smart" wording, marketing slogans, onboarding carousels, identical rounded cards stacked everywhere, or em dashes in UI text. It should feel like a small hand-made journal. Full rules in 02_DESIGN.md.

---
**Every task:** use the browser whenever needed (rule in 00), then commit and push to https://github.com/Pashvinder/usloop.git.
