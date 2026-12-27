# Authenticated quote persistence

The Quote tab now stores its current revision in PostgreSQL. Revisions are checked while the project is locked, and issue compares the proposed BOQ against the same project projection and overlap rules used by the CSV. Each issue also writes an immutable record, readable through `GET /api/projects/:projectId/quote/issued/:revision`. An existing issued PDF can reopen after BOQ changes, and a revision requires BOQ refresh and explicit review. Older browser-local data is offered as a draft when the server has no record. The browser copy remains intact.

The additive `project_quotes` and `issued_project_quotes` schema must be provisioned by Seat 2 before switching environments to this successor. The isolated run applied it on disposable PostgreSQL. Subsequent edits retain prior issued revisions. A download history selector is outside this handoff.

Tested source `edfb454ea636a4ee3061150766eb29468dc08149` starts at Seat 2 runtime `b9ab44d8a0f8524508a0bd61930f496d934304ef`. The subsequent frozen `ec2ee960c9f019e263b60be454b1ed0190d3c48f` changes evidence only.

- The existing Group A production browser run passed on Rev02. Its persisted trace, manual measurements, BOQ overlap and estimate protections remained intact.
- A 390px session saved a draft, a fresh 430px session issued it, and a separate desktop session reopened and downloaded it. Both foreign-owner reads and writes were refused. Regeneration left the issued snapshot unchanged. The PDF total was $472.66 and the stubbed share payload matched the exact downloaded bytes.
- The isolated PostgreSQL API test passed optimistic revision checks, stale BOQ and forged overlap refusal, foreign-owner isolation, and historical snapshot retrieval after a later draft update. Web, core, TypeScript and production builds passed.

Reuse the [existing Group A fixture setup](../group-a/README.md#reproduce). After the Group A browser seed run, pass `--server-persistence` to `docs/qa/route-1-quote/browser.py`. The auth fixture uses two synthetic accounts. [Test output and generated PDF](evidence/server-persistence)
