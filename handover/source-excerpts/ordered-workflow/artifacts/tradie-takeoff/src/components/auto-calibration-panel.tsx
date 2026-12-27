import React, { useEffect, useState } from "react";
import { Ellipsis, LoaderCircle, RefreshCw, Wand2, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { formatKnownLength } from "@/lib/plan-capture";

export interface AutoCandidateView {
  id: string;
  label: string;
  unit: "mm" | "m";
  knownDistanceMm: number;
}

export type AutoCalState =
  | { status: "idle" }
  | { status: "running" }
  | { status: "review"; index: number; reviewReason?: string }
  | { status: "noresult"; issue: string | null; needsMmConfirmation?: boolean }
  | { status: "error" };

export function AutoCalibrationGuide({
  state,
  candidates,
  pageNumber,
  saving,
  saveFailed,
  onCancel,
  onRetry,
  onConfirmMm,
  onUse,
  onNext,
  onAdjust,
  onManual,
  onGuidedArea,
}: {
  state: AutoCalState;
  candidates: AutoCandidateView[];
  pageNumber: number;
  saving: boolean;
  saveFailed: boolean;
  onCancel: () => void;
  onRetry: () => void;
  onConfirmMm?: () => void;
  onUse: () => void;
  onNext: () => void;
  onAdjust: () => void;
  onManual: () => void;
  onGuidedArea: () => void;
}) {
  const [showAlternatives, setShowAlternatives] = useState(false);
  useEffect(() => { setShowAlternatives(false); }, [pageNumber, state.status]);

  if (state.status === "running") {
    return (
      <div className="flex items-center gap-2" data-testid="auto-calibration-progress" role="status">
        <LoaderCircle className="animate-spin shrink-0" size={18} />
        <span className="flex-1 text-sm font-semibold">Reading printed dimensions on page {pageNumber}…</span>
        <Button variant="outline" className="h-11 px-4" onClick={onCancel} data-testid="auto-calibration-cancel">Cancel</Button>
      </div>
    );
  }
  if (state.status === "noresult" || state.status === "error") {
    const askMm = state.status === "noresult" && state.needsMmConfirmation && onConfirmMm;
    const text = state.status === "error"
      ? "Auto-calibrate hit a problem reading this page. Your existing scale is unchanged."
      : state.issue || "No single clear dimension was found on this page. Your existing scale is unchanged.";
    return (
      <div className="scale-notice space-y-1.5 rounded-lg p-2" data-testid="auto-calibration-noresult">
        <p className="text-xs font-semibold leading-snug" role="status">
          {state.status === "error" ? "Automatic scale could not read this page." : askMm ? text :
            text.includes("too complex") || text.includes("budget") || text.includes("too many") ? "Sheet too dense for a full scan." :
            text.includes("readable embedded") ? "No readable PDF text on this sheet." :
            text.includes("other length units") ? "Check the drawing units before setting the scale." :
            text.includes("different paper size") ? "The printed scale is for a different paper size." :
            /disagree|conflict/i.test(text) ? "Scale references disagree. Check a known length manually." :
            text.includes("scale") && /different|mixed|not-to-scale/.test(text) ? "No single scale applies safely." :
            text.includes("grouping") ? "Ambiguous printed number." :
            text.includes("explicit mm") ? "Unclear dimension units or endpoints." :
            "Could not match a length to both endpoints."}
        </p>
        <div className="flex items-center gap-1.5">
          {askMm ? <Button type="button" className="h-11 min-w-0 flex-1 px-2 text-xs font-bold" onClick={onConfirmMm}
            disabled={saving} data-testid="auto-calibration-confirm-mm">Yes, use mm</Button> :
          <Button type="button" className="h-11 min-w-0 flex-1 px-2 text-xs font-bold" onClick={onManual} disabled={saving} data-testid="auto-calibration-manual-fallback">
            Tap two points
          </Button>}
          <Button type="button" variant="outline" className="h-11 gap-1 px-2 text-xs" onClick={() => setShowAlternatives(open => !open)}
            aria-label="More calibration options" aria-expanded={showAlternatives} disabled={saving} data-testid="auto-calibration-more">
            <Ellipsis size={14} aria-hidden />More
          </Button>
          <Button type="button" variant="ghost" className="h-11 w-11 shrink-0 px-0" onClick={onCancel} disabled={saving}
            aria-label="Dismiss automatic calibration result" data-testid="auto-calibration-dismiss">
            <X size={16} aria-hidden />
          </Button>
        </div>
        {showAlternatives && (
          <div className="space-y-1.5 pt-1" data-testid="auto-calibration-alternatives">
            {askMm ? <Button type="button" onClick={onGuidedArea} disabled={saving} data-testid="auto-calibration-guided-area">Calibrate area</Button>
              : <p className="text-xs leading-snug">{text}</p>}
            <p className="text-xs leading-snug">Calibrate area uses a printed length you check. Your saved scale stays unchanged until you save.</p>
            <div className="grid grid-cols-2 gap-1.5">
              <Button type="button" variant="outline" className="h-11 px-2 text-xs" onClick={onRetry} disabled={saving} data-testid="auto-calibration-retry">
                <RefreshCw size={14} className="mr-1" />Retry scan
              </Button>
              <Button type="button" variant="outline" className="h-11 px-2 text-xs" onClick={onManual} disabled={saving} data-testid="auto-calibration-manual">Two-point scale</Button>
            </div>
          </div>
        )}
      </div>
    );
  }
  if (state.status === "review") {
    const c = candidates[state.index];
    if (!c) return null;
    return (
      <div className="space-y-2" data-testid="auto-calibration-review">
        <div className="flex items-start gap-2">
          <Wand2 size={16} className="mt-0.5 shrink-0" />
          <div className="min-w-0 text-sm">
            <div className="text-xs font-bold">
              Page {pageNumber} · "{c.label}" · {formatKnownLength(c.knownDistanceMm)} (read as {c.unit})
            </div>
            <div className="text-xs text-muted-foreground">
              {state.reviewReason && <strong>{state.reviewReason} </strong>}
              Check marks 1 and 2.
              {candidates.length > 1 ? ` ${state.index + 1} of ${candidates.length}.` : ""}
            </div>
            <div className="text-xs font-semibold">Page-wide scale. Check details separately.</div>
          </div>
        </div>
        {saveFailed && (
          <p className="text-xs font-medium text-destructive" role="alert">
            Scale not saved. Your existing scale is unchanged. Check your connection and try again.
          </p>
        )}
        <div className="flex flex-wrap gap-2">
          <Button className="h-12 flex-1 font-bold" onClick={onUse} disabled={saving} data-testid="auto-calibration-use">
            {saving ? "Saving…" : "Use this scale"}
          </Button>
          {candidates.length > 1 && (
            <Button variant="outline" className="h-12" onClick={onNext} disabled={saving} data-testid="auto-calibration-other">Choose other</Button>
          )}
          <Button variant="outline" className="h-12" onClick={onAdjust} disabled={saving} data-testid="auto-calibration-adjust">Adjust manually</Button>
          <Button variant="ghost" className="h-12" onClick={onCancel} disabled={saving} data-testid="auto-calibration-dismiss">Cancel</Button>
        </div>
      </div>
    );
  }
  return null;
}
