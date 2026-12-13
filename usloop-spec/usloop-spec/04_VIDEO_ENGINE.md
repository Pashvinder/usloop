# Video engine

## Record (CameraX VideoCapture)
- 720p (nearest supported), portrait, 30 fps, H.264 + AAC, audio always on.
- Stop with a duration limit of 3s, 5s or 120s. Mirror the front camera so the file matches the preview.
- Save to app-private storage `clips/`. Store in Room: id, path, startedAt, durationMs, vlogDate, status (pending/saved). Delete unsaved files on next launch.

## Make vlog (Media3 Transformer)
- One EditedMediaItemSequence, clips sorted by startedAt, in one Composition.
- Each item: Presentation to 720x1280, scale to fit (no cropping), 30 fps.
- Each item gets OverlayEffect with two TextOverlays: **time** (h:mm a) lower left, **date** (d MMM yyyy) lower right, from that clip's startedAt. White handwritten font with soft dark outline so it reads on any footage, 4% margin.
- HDR tone-mapped to SDR. Do not add or replace audio.
- Run from the main looper inside a foreground worker (correct foreground service type per Android version); keep screen on when visible.
- Export to a temp file, verify duration is about the sum of clips, then rename to `vlogs/<date>.mp4`. On failure keep all clips, show Retry, log the reason.
- Also save one JPEG thumbnail (320px).

## Cloud copy
Supabase free files max out at 50 MB. Export share parts from the same clips at 720p, about 2 Mbps video + 96 kbps audio, grouping whole clips into parts of at most 150 seconds. Check each part is under 45 MB; if not, re-encode that part lower. Upload parts and thumbnail, then create database rows last. The player plays parts as one ExoPlayer playlist.

## Gallery
MediaStore into `Movies/USLOOP`. "Save to gallery" works for a preview clip (original), own vlog (full local file), and a friend's vlog (download parts, join with Transformer, then save). Show a confirmation.

---
**Every task:** use the browser whenever needed (rule in 00), then commit and push to https://github.com/Pashvinder/usloop.git.
