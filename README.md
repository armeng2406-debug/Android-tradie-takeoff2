# Tradie Takeoff (Android)

Native Kotlin + Jetpack Compose rewrite of **Tradie Takeoff**, a field-ready estimating, plan calibration, pipe run tracing, and deterministic material takeoff tool.

## Ported Features

- **Dashboard**: Project KPI summary (total projects, active projects, estimated material cost in AUD), live search, project cards with trade/status badges, and New Project creation modal.
- **Project Detail (Brief / Takeoff / Files)**:
  - **Brief**: Editable project details, scope of works, specifications, notes, default waste %, editable raw measurements with immutable lineage protection for sourced trace/finding rows, and normalized SI state display.
  - **Takeoff**: Deterministic calculation engine ported from `@workspace/takeoff-core` (`slab.length × slab.width × slab.depth + waste`, `ceil(pipe.run ÷ pipe.stock_length)`), stage management, and inline line-item editing (stage, waste %, order quantity override, unit rate, notes) with automatic recalculation.
  - **Files**: Zero-permission Android document picker (`ActivityResultContracts.OpenDocument`) for PDF, JPEG, and PNG plans stored locally in app-private storage, native PDF page counting, rule-based plumbing extraction, finding review, and applying confirmed findings as sourced measurements.
- **Plan Viewer & Markup**:
  - Native offline PDF rendering (`android.graphics.pdf.PdfRenderer`) and image viewing with multi-page navigation and zoom.
  - Two-point manual scale calibration persisted per page.
  - Calibrated polyline pipe tracing with live length readout, service color coding (`sewer`, `stormwater`, `water`, `gas`), DN pipe size, notes, and automatic linked `pipe.run` measurement creation/cascade delete.
  - Interactive finding bounding box overlays and review bottom sheet with filter chips, inline editing, and scale-finding guardrails.
- **Starter Data**: Pre-seeded with the **Sample Residential Build** fixture and bundled schematic plan (`Residential_Plumbing_Plan_A101.jpg`) ready to calibrate and trace immediately.

## Architecture & Persistence

- **UI**: Jetpack Compose + Material 3 with bundled **Plus Jakarta Sans** and **Spline Sans Mono** fonts and a custom adaptive launcher icon.
- **State & Navigation**: MVVM (`ViewModel` + `StateFlow` / `collectAsStateWithLifecycle`) with type-safe Navigation Compose routes.
- **Storage**: Room SQLite database with KSP and reactive `Flow` queries.
- **Cloud / Auth Notes**: Replaces PostgreSQL, Replit Auth, Replit Object Storage, and OpenAI classification with local Room persistence, app-private file storage, and the deterministic plumbing rule analyzer.
