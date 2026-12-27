# Resume Tradie Takeoff

Read this before making changes. Owner Armen wants the actual interactive test app on his Samsung with his own plans. He is exhausted by repetition. Continue autonomously, keep updates concise and never claim physical phone verification from desktop tests.

## Authoritative locations

- GitHub https://github.com/armeng2406-debug/tradie-takeoff branch codex/ordered-plan-workflow, worktree /workspace/ordered.
- Earlier baseline recovery/scale-fixture-integration. Main holds Boonara plans and Emergent videos but is not the current implementation baseline.
- Live PUBLIC test https://tradie-takeoff-phone-test.sturdy-boar-6421.chatgpt.site/
- Sites project appgprj_6b27eaa39c208191810c81ffb8744560. Preserve identity and PUBLIC audience explicitly authorised by owner.
- Sites checkout /workspace/sites/tradie-takeoff-phone-test. Its own source repository is managed by Sites. Latest commit a609db5ae1adc72a238ed3848569869f42d6809f.
- Latest successful deployment appgdep_6b27ef2fef608191b81f5287a27f1476, version appgprj_6b27eaa39c208191810c81ffb8744560~appgver_8e5ce10dbe2c8191993b774afde2c239.
- Main development commit 63ef955 contains latest PDF sharpness fix.
- This directory's phone-test-source contains the source of the Sites browser-local API adapter and build wrapper for recovery in another workspace. Do not lose these. No credentials are included.
- Read docs/ordered-plan-handoff.md and docs/coordination/owner-workflow.md too.

## Owner workflow

Five separate tabs above drawing. Scale, Fixtures, Route, Materials, Takeoff, each manually started in order. Keep uploaded original plan bytes and coordinate alignment. User needs upload, scrolling, zoom, switching sheets and drawings, real fixture review, routing, quantities and optional sample prices. Public test link must work without sign-in. Old Cloud preview portal denied phone access repeatedly. Do not send that portal again.

## What works and limitations

Web app and native Android source share core scale, fixture review, routing and page material logic. No signed APK or physical Android acceptance yet. 64 mobile/shared tests passed before latest sharpness change. Native Expo export passed earlier.
Public Sites build uses the actual web React app with a hash router and a browser-local fetch adapter in practice.js. IndexedDB stores projects, uploaded PDF/JPEG/PNG blobs, per-page calibration, proposals, traces and calculator state. Max upload 50 MB each. This is local test storage, not production authenticated backend or cross-device sync. Several server-only actions still return an explicit unavailable error, including cloud AI chat, server recognition, application to project-wide quantities, and some editing/history functions. Do not claim all tools work merely because their UI renders. AutoTrace endpoints currently return empty runs. Quote/cutting tools may have further gaps and need honest auditing.

The adapter overrides fetch for same-origin /api routes and lets real client PDF parsing, calibration, fixture scan and sewer engine run. No real private drawings bundled into public files. Original browser test storage from earlier practice versions is separate from new workspace database. Do not clear user's phone data.

Sample rates live in artifacts/tradie-takeoff/src/lib/sheet-takeoff.ts. Optional sample pricing on Takeoff labels UI and CSV as sample AUD ex GST. Unknown fittings remain unpriced. No supplier rates required.

## Latest user issue and next step

Owner reported blurry Boonara PDF page 13 on Samsung. Investigated planRenderPixelRatio in artifacts/tradie-takeoff/src/lib/plan-load-failure.ts. Changed DPR cap from 2 to 3, longest canvas edge 4096 to 8192, pixel budget 8 million to 16 million. Regression test updated and passed. Sites build and publication succeeded. Actual phone improvement still unconfirmed. Do not claim cap is proven sole cause. Raster source resolution or retained zoom bitmap may also contribute. BufferedPdfPage keeps a 1.5 megapixel preview only while rerendering, worth checking if blur persists.

Next prioritise owner feedback and rendering on actual plan. Then audit every visible tool against adapter support and implement missing functions needed for complete test parity. Retain saved data and review gates.

## Verified live site flows

Created Phone upload verification project via New project dialog, selected plumbing, uploaded two PDFs in batch through Files queue, both saved. Opened first, auto scale saved 5000 mm, fixture scan found seven. Opened second and verified it had no scale. Refreshed and reopened first, scale and seven marks restored. Accepted seven, placed test sewer outlet, confirmed route, confirmed materials, generated sample-priced CSV. Parsed actual CSV href and verified rows. Browser download event timed out, so saving CSV on Samsung remains unverified. Sample routing and prices are test data.

Boonara real page14 earlier tests found 24 proposed marks (6 basin,4 toilet,4 shower,2 bath,8 floor waste), two close pairs. Review required. Synthetic outlet in automated tests only.

## Build and publish recovery

Read Sites skill first. Existing Site get_site and create_source_repository_write_credential supply current credential. Keep credential in memory and pass only stdin. Never commit it or log it. Site helper scripts were absent in runtime, so used native Sites calls plus ordinary Git over HTTPS with a scoped http.extraheader passed via process environment from Python stdin with terminal echo disabled.

1. From web package run node_modules/.bin/vite build --config /workspace/sites/tradie-takeoff-phone-test/vite-phone.config.mts.
2. From Sites checkout run node prepare.cjs. This copies actual web build, adds browser adapter, PDF parser and synthetic practice plan. It removes the three branded drawing images from public output.
3. Commit and push to Site credential's exact remote branch. Package .openai/hosting.json and dist in tar.gz under /workspace.
4. save_site_version with actual pushed full commit SHA and archive path, then deploy_site_version using returned version id. Poll only pending states until succeeded.
5. Verify live public app and preserve audience. Native tools confirm deployment, but cannot confirm owner's Samsung UI.

Sites config .openai/hosting.json contains project_id above and static.directory dist.
Recover checkout using Sites credential if workspace changes. Restore wrapper sources from docs/phone-test-source, adjusting absolute paths when needed. Keep prepare.cjs out of app runtime.
Use COREPACK_HOME=/workspace/scratch/corepack if invoking corepack. Tests can use node --import ./lib/takeoff-core/node_modules/tsx/dist/loader.mjs --test to avoid tsx IPC sandbox issues.

No scheduled agent can be assumed to run after usage reset. New workspace must be explicitly started by owner.

## Latest owner confirmation

Owner confirms the drawing is STILL BLURRY after the resolution increase. This is unresolved. Next investigation must reproduce the PDF on a Samsung-sized high-DPR viewport and inspect source vector/raster content, render sizing, browser pinch versus app zoom and retained bitmap behavior. Merely raising the canvas cap did not resolve the reported problem. Owner requested a one-time continuation at 05:55 Australia/Sydney on 21 December 2026.

## Calibration blocker reproduced at scheduled restart

Owner cannot get past calibration. Ran actual Boonara PDF detector on pages 13 and 14. Page 13 without mm confirmation asks for mm. With confirmation returns zero candidates and "The internal dimension row disagrees with the grid. Check the scale manually." Page14 after mm confirmation returns candidates 5410/1390/1700 with explicit drawing warning requiring endpoint review. Therefore synthetic sample auto-success did not establish Boonara page13 acceptance.

UX defect in components/auto-calibration-panel.tsx noresult flow makes Calibrate area primary, while whole-page manual calibration is hidden under More. Scoped calibration then fails readyScale whole-page requirement, trapping five-stage workflow. Prioritise visible whole-page "Manual: tap two points" fallback for conflicted sheet and verify manual save on page13. Do not bypass inconsistent scale protection or falsely auto-approve a dimension. Need inspect real source geometry to determine genuine mixed scale versus false detector match. Original source is accessible in /workspace/tradie-takeoff PDF. User's Samsung calibration and sharpness remain unresolved.

## Latest continuation update

Web commit 892c11d adds PdfVisibleDetail, a visible-screen crop rendered directly from PDF vectors at device DPR times browser zoom, limited to 6 million pixels per crop. It follows scroll and visualViewport changes and retains full-page fallback. Typecheck passed, production build passed, calibration-panel suite 6 tests passed. Published Sites source 7c24a1cc92d8d2f243f568a7d1ad4147d2aae886, deployment appgdep_6b28cf403a288191a0b558e9fbd05b65.

Live browser uploaded real 27-page Boonara PDF into isolated browser test project, reproduced AutoScale page13 failure, used Tap two points, saved a 5730 mm TEST reference and opened Fixtures. This verifies UI save/unlock only, not correct site measurement (screen-picked endpoints were approximate and reference value was test data). At 150 percent app zoom, detail canvas completed as 1180x659 at crop offset117px, visibly aligned with plan. Browser DPR was1. Samsung quality and pinch-zoom behavior remain unconfirmed. User data was preserved. No source calibration geometry change was shipped.

Diagnostics identified false-looking unmarked direct-witness candidates (vertical1985 text beside horizontal6.78pt stroke;4845 label beside vertical22.68pt stroke). Trial orientation filters did NOT resolve full page13 conflict and were reverted. Existing conservative scale conflict checks remain. Need further investigation before allowing automatic save. Regression for manual fallback now matches the published Tap two points action.

## Samsung recording and page 13 CAD layers

The Samsung recording reached manual step 3 with two points and an empty printed length. Markers covered the ticks, the panel obscured the drawing, and the zoom readout remained 100% as the drawing enlarged. Page 13 had bare architectural strokes incorrectly associated with dimension text on separate PDF optional-content groups. Crowded-row matching now excludes foreign bare strokes for known layered numeric text, retaining symbol-marked alternatives. The real PDF detector returns reviewed candidates including 1300 and 3360 mm after confirming mm. Genuine same-layer conflict and ordinary unlayered conflict checks pass. Hollow markers, offset numbers and clearer empty input/save feedback shipped. Web typecheck, production build, three calibration/geometry test files passed, including 23 Samsung scale tests. Public site version 7 deployment appgdep_6b28d7eff41c8191a9d0d1dd2c197bf6 succeeded. Owner phone verification pending. Panel coverage, browser vs app zoom reporting, and phone sharpness remain open.

## Resumed workspace: pinch-zoom density follow-up

Continued from branch HEAD 379696e in `/workspace/tradie-takeoff` after reading this handover and both referenced workflow notes. The handover commit 7e7c3dc is an ancestor. No owner drawing storage or public site data was changed.

Inspection found `PdfVisibleDetail` capped density at 6 even when its visible crop was small. On a DPR-3 device, pinch zoom above 2x therefore undersamples the physical screen despite spare canvas budget. The renderer now uses device DPR times browser zoom, bounded by the existing 6-million-pixel crop budget. Integer canvas allocation also stays inside that budget. This is a code-level improvement, not proof of the owner's blur cause or Samsung acceptance.

Verification: 35 focused tests passed (PDF detail sizing, load failure, calibration panel, Samsung scale); full library typecheck and web typecheck passed; phone-wrapper production build and prepare.cjs completed using the recovered wrapper under `/workspace/phone-test-recovery`. Packaging checks confirmed adapter inclusion and removal of the three excluded drawing images. No physical Samsung or new real-plan browser verification was performed. Panel coverage, zoom readout and complete five-tool parity remain outstanding.

Publication is blocked in this workspace: `get_site` resolves the existing project and reports latest version 7, but `create_source_repository_write_credential` for that exact project returns `NOT_FOUND` / `Sites project not found`. Do not create a replacement site or claim this fix is live. Existing public URL and version 7 were left intact. Resume publication using the original project identity when source write access is restored.
## Fixture interaction update
Public Sites version 8 published from 7318bc4678081724cdd72575b3445e69ed0635b8. Fixture marks use hollow rings, permit pan and pinch, select on click and require an explicit Move fixture action and destination tap for repositioning. Review labels use the viewer toolbar on the Fixtures step. New scans can anchor an unambiguous FW label to its matching drain symbol. Page 14 replay returned 24 proposals. Individual accuracy, missed page 13 symbols, and physical Samsung gesture acceptance remain open. Overlay, gesture and PDF fixture tests passed; no existing marks migrated.

## Nearby fixture review and drawing selection
The Fixtures panel offers one drainage point or two separate points. For a Shower and FW pair, one point confirms the Shower at the FW position and retains the rejected FW record so rescans respect that review. Selection from the drawing opens Fixtures and places the selected card at the top. Web typecheck and eight fixture tests passed, including one-point count, routing position, and rescan preservation.

## Boonara page 13 fixture shapes
The PDF scanner previously returned only four floor wastes on page 13. The visible WCs are drawn sideways as a half-circle with rails and a straight back. The rectangular bathroom bowls and laundry tubs include an inner waste and a tap in the rim. The scanner now recognises those corroborating CAD shapes near wet areas, and uses nearby laundry labels to distinguish tubs. At 35.28 mm/PDF point, page 13 replay yielded four floor wastes, two WCs, two basins, and two laundry tubs. Page 14 replay remained at its previous 24 proposals. These are provisional marks. The page 13 kitchen sinks and washing machine symbols still require detection work. Rescan adds proposals without resetting accepted marks.

## Fixture review navigation
After confirming an individual fixture or using Accept & next, review selects the next proposed mark in the filtered queue and pans to it at the current zoom. The remaining-fixtures row is tappable for locating the pending mark. Zoom to mark remains available for extra magnification. The viewer aims for the larger visible strip above or below the floating controls and leaves the review panel open. No recognition, storage or drawing data migration changes. Kitchen sink and washing-machine detection and physical Samsung validation remain open.

## Browser pinch zoom on page 13
Resumed at dfea96e. The live version 15 HTML and local wrapper both included maximum-scale=1. Mobile Chromium at 390×844, DPR 2.625 stayed at visualViewport.scale 1 when asked for 2.5 and 4 via CDP. After removing the cap, the isolated wrapper with a local adapter upload of the original 27-page Boonara PDF showed page 13 at 100%, 250%, 400%, then 100%. The zoom indicator now includes browser magnification. The detail canvas uses the allocated pixel dimensions divided by density to avoid fractional stretching. The 400% crop was 987 pixels across for 94 CSS pixels. This verifies rendering density in emulation only. Physical Samsung sharpness and touch acceptance remain open. 81 focused tests passed plus web typecheck and phone wrapper build.

Publication remains blocked. The original project resolves via get_site but is absent from list_sites and the source credential request returned NOT_FOUND twice. Keep the same public origin and local database when publishing once Sites write access returns. No changes to storage or workflow gates.
