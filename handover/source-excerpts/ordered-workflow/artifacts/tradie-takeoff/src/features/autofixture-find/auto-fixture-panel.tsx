import { useEffect, useLayoutEffect, useRef, useState } from "react";
import type { AutoRouteDetection } from "@workspace/api-client-react";

import type { PDFPageProxy } from "pdfjs-dist";
import type { useAutoRoute } from "@/hooks/use-auto-route";
import { fixtureCategories, type FixtureCategory, type PageScope } from "./review";
import { readPdfFixtureProposals } from "./pdf-fixtures";
import { fixtureSchedule } from "./fixture-schedule";

type State = ReturnType<typeof useAutoRoute>;
const categoryName = (value: string) => value.replaceAll("_", " ");

export function AutoFixturePanel({
  state, scope, calibratedWidthMm, onScanChange, fileName, pageReady, readPdfPage, onFocusPlan, onLocate, onProjectSchedule, drawingSelection,
}: {
  state: State;
  drawingSelection: number;
  calibratedWidthMm?:number;
  onScanChange?:(busy:boolean)=>void;
  scope: PageScope;
  fileName: string;
  pageReady: boolean;
  readPdfPage: () => PDFPageProxy | null;
  onFocusPlan: () => void;
  onLocate: (fixture: AutoRouteDetection, zoomIn?: boolean) => void;
  onProjectSchedule?: () => void;
}) {
  const [filter, setFilter] = useState<FixtureCategory | "all">("all");
  const [placementCategory, setPlacementCategory] = useState<FixtureCategory>("toilet");
  const [result, setResult] = useState<{ scope: string; message: string; error: boolean } | null>(null);
  const [scanning, setScanning] = useState(false);
  useEffect(()=>{onScanChange?.(scanning);return ()=>onScanChange?.(false);},[scanning,onScanChange]);
  const busy = useRef(false);
  const scopeKey = JSON.stringify([scope.fileId, scope.revision, scope.pageNumber]);
  const currentScope = useRef(scopeKey);
  currentScope.current = scopeKey;
  const status = result?.scope === scopeKey ? result : null;
  const schedule = fixtureSchedule([{ projectId: scope.projectId, fileId: scope.fileId, fileName, revision: scope.revision, pageNumber: scope.pageNumber, proposal: state.proposal }]);
  const selected = schedule.entries.find(row => row.detection.id === state.selectedDetectionId);
  const visible = schedule.entries.filter(row => row !== selected && (filter === "all" || row.detection.type === filter));
  const panel = useRef<HTMLElement>(null);
  useLayoutEffect(() => {
    const dock = panel.current?.closest('[data-testid="tool-dock-scroll"]');
    if (dock) dock.scrollTop = 0;
  }, [drawingSelection, state.selectedDetectionId]);
  const canEdit = state.canEdit && pageReady;
  const pending = schedule.entries.filter(row => row.detection.status === "proposed" &&
    (row === selected || filter === "all" || row.detection.type === filter));
  const next = pending.find(row=>row.detection.id===state.selectedDetectionId)??pending[0];
  function inspect(mark: AutoRouteDetection, zoomIn = false) {
    state.setSelectedDetectionId(mark.id);
    onLocate(mark, zoomIn);
  }
  function accept(mark: AutoRouteDetection) {
    state.updateDetection(mark.id, {status: "confirmed"});
    const index = pending.findIndex(row => row.detection.id === mark.id);
    const following = pending[index + 1] ?? (index > 0 ? pending[0] : undefined);
    if (following) inspect(following.detection);
    else state.setSelectedDetectionId(mark.id);
  }
  const canScan = canEdit && !!readPdfPage() && !scanning;

  async function scan() {
    const page = readPdfPage();
    if (!page || busy.current) return;
    busy.current = true;
    setScanning(true);
    try {
      const proposals = await readPdfFixtureProposals(page, scope, calibratedWidthMm ? calibratedWidthMm/page.getViewport({scale:1}).width : undefined);
      if (currentScope.current !== scopeKey || readPdfPage() !== page) return;
      const added = state.importFixtureMarks(scope, proposals);
      setResult({
        scope: scopeKey, error: false,
        message: proposals.length
          ? `${proposals.length} fixture marks found. ${added} new proposals. Check each mark against the drawing.`
          : "No supported labels or symbols found. Place fixtures manually.",
      });
    } catch (error) {
      if (currentScope.current === scopeKey) setResult({ scope: scopeKey, error: true,
        message: error instanceof Error ? error.message : "Fixture scan failed." });
    } finally {
      busy.current = false;
      setScanning(false);
    }
  }

  function add() {
    state.setPlacementMode({ kind: "fixture", type: placementCategory });
    onFocusPlan();
  }

  function renderMark({ detection, hold }: (typeof visible)[number]) {
      const selected = detection.id === state.selectedDetectionId;
      return <article aria-label={detection.label} key={detection.id} className={`rounded border p-2 text-xs ${selected ? "border-primary" : "border-current"}`}>
        <p className="font-bold">{detection.label} · {detection.status === "confirmed" ? "Accepted" : detection.status === "rejected" ? "Rejected" : "Proposed"}{selected ? " · Selected" : ""}</p>
        {hold && <p role="note">{hold}. Review the marks before using quantities.</p>}
        <p>{detection.evidence}</p>
        <div className="flex flex-wrap items-center gap-1">
          <select className="min-h-11" aria-label={`Category for ${detection.label}`} value={detection.type}
            disabled={!canEdit} onChange={event => state.updateDetection(detection.id, { type: event.target.value as FixtureCategory, status: "proposed" })}>
            {fixtureCategories.map(type => <option key={type} value={type}>{categoryName(type)}</option>)}
          </select>
          <button type="button" className="fp-btn" disabled={!canEdit || detection.type === "other" || detection.status === "confirmed"}
            onClick={() => accept(detection)}>Accept</button>
          <button type="button" className="fp-btn" disabled={!canEdit || detection.status === "rejected"}
            onClick={() => state.updateDetection(detection.id, { status: "rejected" })}>Reject</button>
          <button type="button" className="fp-btn" disabled={detection.status === "rejected"} onClick={() => {
            state.setSelectedDetectionId(detection.id);
            onLocate(detection, true);
          }}>Find on drawing</button>
          <button type="button" className="fp-btn" disabled={!canEdit} onClick={() => state.removeDetection(detection.id)}>Remove mark</button>
        </div>
        <button type="button" className="fp-btn" disabled={!canEdit || detection.status === "rejected"} onClick={() => {
          state.setSelectedDetectionId(detection.id);
          state.setPlacementMode({kind: "move_fixture", id: detection.id});
          onFocusPlan();
        }}>Move fixture</button>
      </article>;
  }

  return <section ref={panel} aria-label="AutoFixture Find" data-testid="autofixture-panel" className="space-y-2">
    <p className="font-bold">Fixtures · Page {scope.pageNumber}</p>
    <div className="fixture-scan-action rounded-lg">
      <button type="button" className="fp-btn w-full font-bold" disabled={!canScan} onClick={() => void scan()} data-testid="autofixture-scan">
        {scanning ? "Scanning fixtures…" : "Scan for fixtures"}
      </button>
    </div>
    {status && <p role={status.error ? "alert" : "status"}>{status.message}</p>}
    {next && <div className="rounded border p-1">
      <button type="button" className="fp-btn w-full justify-start" disabled={!canEdit}
        onClick={() => inspect(next.detection)} data-testid="fixture-review-locate">
        {next.detection.label} · {pending.length} remaining in view
      </button>
      <div className="mt-1 flex flex-wrap gap-1">
        <button type="button" className="fp-btn" disabled={!canEdit} onClick={() => inspect(next.detection, true)}>Zoom to mark</button>
        <button type="button" className="fp-btn" disabled={!canEdit || next.detection.type === "other"}
          onClick={() => accept(next.detection)}>Accept &amp; next</button>
      </div>
    </div>}
    {selected && renderMark(selected)}
    {!pending.length && !!state.unresolvedFixturePairs.length && <button type="button" className="fp-btn"
      onClick={e=>e.currentTarget.closest("section")?.querySelector('[aria-label="Nearby mark review"]')?.scrollIntoView({block:"nearest"})}>
      Review {state.unresolvedFixturePairs.length} nearby pairs
    </button>}
    <div className="flex flex-wrap gap-1">
      <button type="button" className="fp-btn" disabled={!canEdit || !state.dirty || state.isSaving} onClick={state.saveNow}>Save reviews</button>
      {onProjectSchedule && <button type="button" className="fp-btn" disabled={scanning} onClick={onProjectSchedule}>Project fixture schedule</button>}
    </div>
    <p role="status">{state.saveState === "saved" ? "Reviews saved" : state.isSaving ? "Saving reviews…" : state.isLoading ? "Loading saved reviews…" : "Reviewed marks are shared with AutoRoute."}</p>
    {!!visible.length && <p className="text-xs">{state.fixtures.filter(f=>f.status==="confirmed").length} accepted · {state.fixtures.filter(f=>f.status==="proposed").length} to check. Resolve nearby pairs below.</p>}
    {state.loadFailed && <button type="button" className="fp-btn" onClick={state.retryLoad}>Retry loading reviews</button>}
    {state.saveState === "error" && <p role="alert">Changes could not be saved. Check the connection and retry Save reviews.</p>}
    {state.reviewSave === "error" && state.saveState !== "error" && <p role="alert">
      Reviews on another page could not be saved. <button type="button" className="fp-btn" onClick={state.retryReviews}>Retry save</button>
    </p>}
    <div className="flex flex-wrap items-end gap-1">
      <label className="text-xs">Fixture type
        <select aria-label="Fixture type filter" className="ml-1 min-h-11" value={filter} onChange={event => setFilter(event.target.value as typeof filter)}>
          <option value="all">All types</option>
          {fixtureCategories.map(type => <option key={type} value={type}>{categoryName(type)}</option>)}
        </select>
      </label>
      <label className="text-xs">Missed fixture type
        <select aria-label="Missed fixture type" className="ml-1 min-h-11" value={placementCategory} onChange={event => setPlacementCategory(event.target.value as FixtureCategory)}>
          {fixtureCategories.filter(type => type !== "other").map(type => <option key={type} value={type}>{categoryName(type)}</option>)}
        </select>
      </label>
      <button type="button" className="fp-btn" disabled={!canEdit} onClick={add}>Add missed fixture</button>
    </div>
    {!!schedule.counts.size && <ul aria-label="Page fixture counts" className="text-xs">
      {[...schedule.counts].map(([type, count]) => <li key={type}>
        {categoryName(type)}: {count.approved} approved · {count.proposed} proposed · {count.held} held · {count.rejected} rejected
      </li>)}
    </ul>}
    {!selected && !visible.length && <p className="text-xs">No matching fixture marks on this page.</p>}
    {visible.map(renderMark)}
    {!!state.unresolvedFixturePairs.length && <ul aria-label="Nearby mark review">
      {state.unresolvedFixturePairs.map(pair => {
        const first = state.detections.find(mark => mark.id === pair.firstId);
        const second = state.detections.find(mark => mark.id === pair.secondId);
        if (!first || !second) return null;
        const marks = [first, second];
        const shower = marks.find(mark => mark.type === "shower");
        const showerDrain = shower && marks.some(mark => mark.type === "floor_waste");
        const choices = showerDrain ? [shower] : marks;
        return <li key={pair.key} className="space-y-1 rounded border p-2 text-xs">
          <p>Do {first.label} and {second.label} share one drainage point?</p>
          {choices.map(mark => <button key={mark.id} type="button" className="fp-btn"
            disabled={!canEdit || mark.type === "other"} onClick={() => state.combineFixtures(pair.key, mark.id)}>
            {showerDrain ? "One point · keep Shower" : `One point · keep ${mark.label === marks.find(other => other.id !== mark.id)?.label ? (mark.id === first.id ? "first mark" : "second mark") : mark.label}`}
          </button>)}
          <button type="button" className="fp-btn" onClick={() => state.confirmDistinctFixtures(pair.key)}
            disabled={!canEdit || first?.status !== "confirmed" || second?.status !== "confirmed"}>Two separate points</button>
        </li>;
      })}
    </ul>}
  </section>;
}
