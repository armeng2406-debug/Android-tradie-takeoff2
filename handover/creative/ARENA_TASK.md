# Arena task — review and polish the full Tradie Takeoff ad

Ace says the previous versions have too many glitches, abrupt scene starts and poor cuts. He wants a natural, photorealistic human ad with a good, smooth interface. More interface time is not his preferred solution to the acting/editing problems. Review the actual movie first, as this repository's README requests, then correct the edit using completed footage.

## Exact starting version

- [Current full movie](https://drive.google.com/file/d/1GWr-xqFcZeTghF5eIGNMjDorWMibCgKQ/view?usp=drivesdk): 111.541667 s, 2,677 frames at 24 fps.
- Phone copy: 10,822,435 bytes, MD5 `d274f813772ce20dbe19a7ada2bbedf2`.
- Master: 40,418,215 bytes, MD5 `f73c3cdf438d802705b054dd135c270e`.
- [Previous coordination and current-source reference](https://github.com/armeng2406-debug/tradie-takeoff/pull/28#issuecomment-6393588881).
- Source assembly: `revision14/assemble_continuity_cut.py`. All paths below are relative to this task folder unless otherwise stated.

Drive is private. If it cannot be opened, use the self-contained source and completed-media indexes in this repository; rebuild commands are in root `START_HERE.md`. Do not claim to have watched a movie you could not play. A successful decode or contact sheet is not a normal-speed playback review with sound.

## Work to do

1. Watch the entire current cut with sound at normal speed. Inspect suspicious sections frame by frame. Record remaining problems as timecode, visible/audible defect, source shot, severity and proposed correction. Distinguish edit mistakes from artifacts baked into generated footage. Commit this first review note before changing the edit.
2. Make one coherent existing-footage edit in a new branch, for example `arena/tradie-ad-continuity`. Fix remaining scene order, poses/phone position, cut timing, dialogue handles, captions and sound continuity. Use purposeful human reaction/detail coverage; avoid adding extra app screens just to hide every problem. Dissolving between misaligned people is not a repair.
3. Export one complete portrait master and one Android-friendly MP4. Review the complete export again with sound, including every scene join. Return the actual files or accessible provider download links, the editable source/EDL and a concise before/after defect log in a reviewable PR. Do not return only isolated clips or mark the movie approved on Ace's behalf.

Continue ordinary reversible editing without repeatedly asking Ace to approve each cut. This assignment uses existing media. If a source section is genuinely unusable, mark it and provide the smallest replacement-shot brief and estimated credit cost; do not submit a new paid generation as part of this review/edit handoff. No subscriptions, campaign publication, app changes, branch merges or deployment are part of this task.

## Priority checks in this current cut

| Current time | Check |
| --- | --- |
| 15.208–22.500 | Does the worker-listening coverage make the explanation pickup feel natural? Keep the sewer location, depth and grade explanation clear. |
| 57.625–63.542 | Supplier instruction is now one take. The worker holds the phone after the prior app insert; the transfer is implied. Judge whether that still feels like a continuity problem. |
| 66.542–77.417 | The concreter now approaches before joining the group. Retain the entrance; do not put him beside the phone before he arrives. The brand name uses existing B2 audio over continuous F1 picture; assess voice/sync. |
| 77.417–82.250 | Hero says his native “Just that easy”, then the concreter hesitates. Cropped 720p coverage is softer; judge the pose/framing transitions and the word variation against the requested payoff. |
| 82.250–87.667 | Release/receiving edit. HANDOFF source 3.625–4.166667 is deliberately excluded because the phone floats in front of his face. Judge the cut at **85.875** and allow him to settle and look down before entering the app. Do not reintroduce the defective flight frames. |
| 87.667–101.542 | Keep the concrete command, visible numerical calculation, quantity review/approval and request coherent. The mismatched GH and H2 actor pictures were removed; their native dialogue is retained over the app. |
| 101.542–108.542 | “The next day” card, pour and concreter payoff. Check the time transition, ambience and closing line. |
| 108.542–111.542 | Supplied shirt-style angular monogram and prelaunch CTA. The old plain `TT` end logo was rejected; do not restore it. |

Also review the whole opening, all dialogue starts/ends, apparent identity/background changes, captions, image softness and overall pacing. Ace's original creative direction included the stressed 4 AM paperwork opening. This current baseline begins at the morning conversation; flag that story gap and check for an already-completed suitable night shot before proposing any new render. Do not claim the night opening is present in this baseline.

## Preserve the agreed story and presentation

- Realistic people and natural Australian conversation. Keep the hero's appearance consistent with the accepted night/4 AM character; no cartoon or new unrelated actor.
- Morning worker asks whether the drainage drawings are ready; boss demonstrates the app and teaches his worker. Include marking the sewer location, its depth and the selected grade.
- Architectural plan with routes visibly drawing, live illustrative fitting counts, footing detection, preferred-route question, spoken reply and recalculation. Keep Ainsley's accepted talkback audio.
- Preserve Ace's corrected concept plan: direct main/WC access, fixture-charged floor waste gullies, the two corrected stack vents and current limited inspection-opening layout. These are the supplied illustrative drawing requirements, not a new compliance claim.
- Reviewed layout and material list/estimate, then a request to the supplier for 8 AM tomorrow. Display request awaiting supplier confirmation; do not imply that an actual order or guaranteed delivery occurred.
- Hero's easy-workflow payoff, concreter's initial doubt, phone handoff, multi-trade selector, concrete calculation, then next-day pour and matching payoff.
- Visible example calculation: 6 × 4 × 0.10 = 2.40 m³ net; optional 10% allowance shown separately as 2.64 m³. Preserve units and review before sending.
- Keep `Concept demonstration · Planned features`, illustrative quantities/prices and `In development` framing. The ad demonstrates a planned workflow, not verified live product capability.
- Use `revision11/brand_logo.py` / `revision11/tradie-monogram.svg` for the shirt-style mark. Trade names cover builders, plumbers, concreters, carpenters, bricklayers, formworkers and landscapers.

## Delivery and communication

Reply on the linked task issue with: received/start status, the first timecoded review, actual edit/export status and any precise blocker. An issue being posted does not mean Arena has started; acknowledge it explicitly. Use a PR for the new edit source. Link the current full review MP4 there and report whether normal-speed sound playback was actually possible. Keep older exports identifiable and preserve originals.

Codex's preceding checks were full master/mobile decode, exact frame count, non-overlapping subtitles and frame-sequence inspection. Independent normal-speed playback with sound remains outstanding. Do not call the new edit perfect solely because those technical checks pass.
