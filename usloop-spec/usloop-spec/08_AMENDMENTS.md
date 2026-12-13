# Amendments

1. **Dark and light mode**
- Toggle in my profile; remember the choice; first launch follows the phone.
- Dark: plain background `#1F1D1B`, text and outlines `#F5F0E8`, same pastels with dark text on them. Doodles and logo must stay visible.
- This replaces "Light theme only".

2. **Double tap to flip camera**
- Double tap on the viewfinder switches front/back. No hint or text about it anywhere. Keep the flip button. Disabled while recording.

3. **Front flash (Snapchat style)**
- With front camera and flash on: a soft warm-white ring of light around the preview, face still clearly visible, screen brightness at maximum.
- Small sliders for warmth and intensity; remember them.
- Light turns on just before recording, stays on for the whole clip, then restores the old brightness. It must not appear as a border in the saved video.

4. **Profiles**
- Add a 4th bottom tab: **Me**. The same profile layout is used for me and for friends.
- Shows profile photo, username, total vlog count, then vlogs in a vertical scrolling stack, newest on top, each with thumbnail and date.
- Filter below the header: All, a specific date, or a from-to date range. Show an empty state and a Clear button.
- On a friend's profile, show and count only vlogs they shared with me.
- Open a friend's profile by tapping their photo or name in the chat header.

5. **Profile photo**
- Optional. Pick from gallery, crop to a circle, compress to under 300 KB. Default: first letter in a pastel circle.
- Optional doodle decorations around the photo (`none`, `flower crown`, `cat ears`, `stars`, `hearts`, `leaves`), drawn in the app's hand-drawn style. Default `none`. Friends see the chosen one.

6. **Friend nicknames**
- Set, edit or remove from the friend's profile. Only I see it. Use it in friends list, chat header, calendar and notifications, with the real username on their profile.

7. **Backend**
- `profiles`: add `avatar_path text` and `avatar_decor text`. Users can update only these two columns on their own row (RLS plus column grants).
- New table `nicknames(owner, friend, nickname, primary key(owner, friend))`, readable and writable only by owner.
- New private bucket `avatars`, path `<user_id>/avatar.jpg`: owner can write, signed-in users can read.
- Add these to `supabase/schema.sql`.

8. **Checks before finishing**
- Every screen readable in both themes; double tap works; front flash restores brightness even if the app is closed mid-recording; a friend cannot see vlogs that were not shared; a nickname is never visible to the other person.
