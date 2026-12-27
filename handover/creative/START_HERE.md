# Arena — start with the Tradie Takeoff video

This repository is the video/photos editing workspace Ace has connected to Arena. The first assignment is [the full Tradie Takeoff ad review and polish](projects/tradie-takeoff/ad06/ARENA_TASK.md).

The current full cut is **111.541667 seconds** (approximately 1 minute 52 seconds):

https://drive.google.com/file/d/1GWr-xqFcZeTghF5eIGNMjDorWMibCgKQ/view?usp=drivesdk

Read `projects/tradie-takeoff/ad06/ARENA_TASK.md` before editing. Start by checking playback, then make the existing-footage corrections in a separate branch and return one complete MP4. The assignment includes the current source, completed-media download indexes, transcripts, brand monogram, architectural plan and screen animation. No new video generation is required to prepare or reproduce the current cut.

## Reproduce the current cut

Use Python 3, Pillow, NumPy, FFmpeg/ffprobe and DejaVu Sans. From the repository root:

```bash
python3 projects/tradie-takeoff/ad06/revision14/bootstrap_current_cut.py
python3 projects/tradie-takeoff/ad06/revision11/render_screens.py
python3 projects/tradie-takeoff/ad06/revision14/assemble_continuity_cut.py
python3 projects/tradie-takeoff/ad06/revision14/review_cut.py
```

The bootstrap's default downloads already-completed sources and prepares the accepted audio mix. Do **not** use its `--render` option for this baseline: that option intentionally reconstructs the older rejected 111.875-second cut for comparison. The new assembly outputs `projects/tradie-takeoff/ad06/revision14/Tradie_Takeoff_Continuity_Review.mp4`.

Binary movies, WAVs and generated inspection images are downloaded/rendered locally, not committed to Git. Their omission from this repository does not mean they have not been generated. Download indexes are in `revision11/production.json` and `revision13/production-fixes.json`; those indexes contain completed media only, not a request to generate anything.

## Origin and boundaries

The source snapshot is pinned to `armeng2406-debug/tradie-takeoff` commit `845452ecf41844ad384853e5f5a4fd0bbca3ac7d`, originally under `docs/marketing/ads`. See `SOURCE_ORIGIN.json` for source hashes and the deliberately reduced media indexes.

Use this repository for the new video review/edit branch. The application, calculators, website marketing branch and PR #28 remain in their existing repository. This preparation does not merge, deploy or publish anything and does not mean Arena has already accepted or completed the task.
