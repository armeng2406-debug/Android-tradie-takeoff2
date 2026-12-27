# Tradie Takeoff handoff · 21 December 2026

Worktree /workspace/ordered on codex/ordered-plan-workflow, based on recovery/scale-fixture-integration at 0138cb8. Preserve other worktrees. The main branch hosts the Boonara PDF and two Emergent reference recordings. The separate earlier PR 129 targets main and is not the integration baseline.

## Owner decision

Five separate tabs above the drawing. Each opens its own section. The plumber initiates Scale, Fixtures, Route, Materials, Takeoff in that order. Never start the next stage automatically. Keep the plan and saved decisions in place. Use the existing app and docs/coordination/owner-workflow.md. Do not ask the owner to repeat the workflow or upload the drawings.

## Working build

The web viewer has gated tabs, calibrated PDF wet-area symbol detection, review, saved sewer routing, quantity-first materials and optional fittings, a saved-input cross-check and CSV export. The project-wide quantity hold remains intact. The native Android PDF rail has the same order and uses the web proposal API. The separate legacy manual counts tool in view options still uses its calculator records. Images retain the original manual tools. No production deployment or signed APK.

## Reproduce and resume

Use Corepack pnpm 10.26.1 with COREPACK_HOME=/workspace/scratch/corepack. Run typecheck:libs first. Build and test @workspace/tradie-takeoff and @workspace/tradie-takeoff-mobile. Android Expo export with source maps passed scripts/verify-android-export.cjs. The private Cloud preview on port 3000 serves dist/public and the real API with an isolated Postgres test account and local file adapter. The launcher is /workspace/scratch/runtime/serve.sh. Never deploy this test adapter. The browser test scripts are /workspace/scratch/check.py and flow4.py. Use a fresh isolated test database, never clear the owner's preview after handoff.

Check Boonara page 14 A202[01]. Confirm mm and inspect the 5410 mm reference. 24 proposed points include 4 toilets, 6 basins, 4 showers, 2 baths and 8 floor wastes counting shower wastes separately. Two adjacent pairs require manual review. A temporary test connection exercises routing only. Do not treat it as a site connection. Test rates on 6 basins at 10.25 and 3 additional bends at 2.50 produced 69 AUD ex GST with remaining lines unpriced.

## Next work

Prioritise Samsung verification of placement, zoom, save and reopen, and CSV sharing. Then add native manual fittings, clearer zoomed marker review and more drawings for vector detection tests. Keep the count-once hold until manual, revision and cross-sheet duplication are resolved. Current takeoff is page-only. Pricing is deferred by the owner. Default to counts and pipe length. Fitting names and quantities are stored on this browser, scoped by account, project, file, page, calibrated route and fixture review. Rates stay in memory only. Routing uses the existing geometric sewer engine and needs a user-selected connection. The wet-area matcher requires supported vector geometry, room labels and FW symbols. Preserve fallback manual placement. Keep private plans out of commits and never treat preview QA as production acceptance.


## Quantity-only checkpoint

The owner wants to test the rest of the app before returning to pricing. No rate lookup or pricing input is needed. The web workflow exports drawing, page, material, quantity and unit with no financial columns by default. Fittings are manual entries. Reopening a saved route requires checking it again before Materials. Drafts never restore approvals or generated totals. The isolated browser test on page 14 passed with a synthetic connection and three sample bends, including a reload, a route recheck and fitting restoration. These test quantities are not site measurements. The temporary test server was stopped. Run the optional private PDF regression by setting BOONARA_TEST_PDF to the absolute PDF path when running the web suite.


## Android PDF checkpoint

The PDF viewer now runs fixture detection locally inside the WebView after whole-page calibration. Choose Find fixtures, review numbered marks and resolve close pairs. Tap Set connection and mark the actual sewer connection before Auto route. Check the paths, confirm the route, open Materials, confirm materials and open Takeoff to share the quantity CSV. Each stage requires a user action. Native rows cover fixture quantities and shared pipe length only. No prices or fitting assumptions. Edits clear prior runs and approvals. The client rechecks saved inputs before writes and export. Concurrent writes still need atomic revision checking on the server.

Run node scripts/sync-fixture-detector.cjs from the mobile package after changing the shared scanner. The 59 mobile tests with BOONARA_TEST_PDF set include the WebView script with a simulated message bridge, real PDF page 14, a test scale of 35.27 mm per PDF point, two explicit pair checks and an in-memory outlet through geometry and CSV. No private drawings or site records are written by this test. A physical Android test and an authenticated native round trip remain outstanding.
