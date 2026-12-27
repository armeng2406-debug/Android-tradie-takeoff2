import type { PDFPageProxy } from "pdfjs-dist";
import type { Point } from "./plan-capture";
import { crowdedDimensionRows, MAX_PAGE_OPERATORS, gridDimensions, dimensionGeometry, isoPaperIndex, type Segment } from "./dimension-geometry";

export interface DimensionCandidate {
  id: string;
  label: string;
  unit: "mm" | "m";
  knownDistanceMm: number;
  points: [Point, Point];
  width: number;
  height: number;
  // Keep the endpoints for scale agreement tests, but never offer this
  // reference for saving when the longer, checked grid is available.
  verificationOnly?: boolean;
}
export interface DetectionResult { unmarkedOnly?: boolean; canReviewMarkedDimensions?: boolean; scaleConflict?: boolean; reviewReason?: string; needsMmConfirmation?: boolean; candidates: DimensionCandidate[]; issue: string | null }
export interface PrintedDimensionCalibration {
  sourcePoint1X: number;
  sourcePoint1Y: number;
  sourcePoint2X: number;
  sourcePoint2Y: number;
  coordinateSpaceWidth: number;
  coordinateSpaceHeight: number;
  knownDistanceMm: number;
  mmPerCoordinateUnit: number;
  sourceMethod: "printed_dimension_auto";
  sourceLabel: string;
}

type Matrix = number[];
type Label = { text: string; center: Point; height?: number; crosswiseAxis?: "x" | "y"; depthNote?: boolean };
const transform = (m: Matrix, p: Point): Point => ({ x: m[0] * p.x + m[2] * p.y + m[4], y: m[1] * p.x + m[3] * p.y + m[5] });
const length = (s: Segment) => Math.hypot(s.b.x-s.a.x, s.b.y-s.a.y);
const MAX_CALIBRATION_REFERENCE_MM = 10_000_000;
const samePoint = (a: Point, b: Point) => Math.hypot(a.x-b.x, a.y-b.y) < 1;
const sameSpan = (a: Segment, b: Segment) =>
  (samePoint(a.a,b.a) && samePoint(a.b,b.b)) || (samePoint(a.a,b.b) && samePoint(a.b,b.a));

function hasEndpointMark(p: Point, horizontal: boolean, lines: Segment[], budget: { remaining: number },
  maxExtension = Infinity) {
  const along = (q: Point) => horizontal ? q.x : q.y;
  const across = (q: Point) => horizontal ? q.y : q.x;
  const hits = lines.filter(s => {
    if (--budget.remaining < 0) return false;
    const a = across(s.a)-across(p), b = across(s.b)-across(p);
    if (Math.abs(a-b) < 3 || length(s) > 100) return false;
    if (a*b > 0 || Math.min(Math.abs(a), Math.abs(b)) > maxExtension) return false;
    const t = -a/(b-a);
    return Math.abs(along(s.a)+t*(along(s.b)-along(s.a))-along(p)) < 2.5;
  });
  // A witness/tick crosses the endpoint; an arrow needs two opposing sides.
  return hits.some(s => {
    const a = across(s.a)-across(p), b = across(s.b)-across(p);
    return Math.min(a,b) <= -2 && Math.max(a,b) >= 2;
  }) || (hits.some(s => Math.max(across(s.a)-across(p), across(s.b)-across(p)) >= 3)
    && hits.some(s => Math.min(across(s.a)-across(p), across(s.b)-across(p)) <= -3));
}

/** Deterministic geometric matching, also exported for strict regression fixtures. */
export function matchDimensions(labels: Label[], lines: Segment[], width: number, height: number, confirmMm = false, denseWithoutGrid = false,
  verifiedGridScales: number[] = []): DetectionResult {
  const dimensionLabels = labels.filter(l => /^\s*\d(?:[\d.,\u00a0 ]*\d)?\s*(?:mm|m|metres|meters|millimetres|millimeters)?\s*$/i.test(l.text));
  if (dimensionLabels.length > 200 || lines.length > 4000) return { candidates: [], issue: "This page has too many dimensions or vector segments to match safely. Use guided manual calibration." };
  const ratios = new Set(labels.flatMap(l => [...l.text.matchAll(/\b1\s*:\s*(\d+(?:\.\d+)?)\b/g)].map(m => m[1])));
  if (ratios.size > 1) return { candidates: [], issue: "This page declares different detail scales. Calibrate the area you measure manually; one page scale cannot safely cover these details." };
  // "detail"/"inset" text may be a cross-reference or title ("See A02...",
  // "Drainage detail and scale check") rather than proof of mixed scales on
  // this page. Only reject when detail text is spatially associated with
  // dimension spans on this page. "not to scale"/"NTS" is an explicit
  // statement and remains a blanket refusal.
  const detailLabels = labels.filter(l => /\b(?:detail|inset)\b/i.test(l.text));
  if (detailLabels.length > 0) {
    const detailNearDimension = detailLabels.some(dl =>
      lines.some(line => {
        const dx = Math.abs(line.b.x-line.a.x), dy = Math.abs(line.b.y-line.a.y);
        const horizontal = dy < 1 && dx >= 30, vertical = dx < 1 && dy >= 30;
        if (!horizontal && !vertical) return false;
        const across = horizontal ? line.a.y : line.a.x;
        const lo = horizontal ? Math.min(line.a.x,line.b.x) : Math.min(line.a.y,line.b.y);
        const hi = horizontal ? Math.max(line.a.x,line.b.x) : Math.max(line.a.y,line.b.y);
        const offset = Math.abs(horizontal ? dl.center.y-line.a.y : dl.center.x-line.a.x);
        const along = horizontal ? dl.center.x : dl.center.y;
        return offset <= 24 && along >= lo+(hi-lo)*0.15 && along <= hi-(hi-lo)*0.15;
      })
    );
    if (detailNearDimension) return { candidates: [], issue: "This page identifies a detail, inset or not-to-scale area with dimensioned spans. I cannot establish one safe page-wide scale. Use a manual reference in the specific area you measure." };
  }
  if (labels.some(l => /\b(?:not\s+to\s+scale|NTS)\b/i.test(l.text))) return { candidates: [], issue: "This page identifies a detail, inset or not-to-scale area. I cannot establish one safe page-wide scale. Use a manual reference in the specific area you measure." };
  const candidates: DimensionCandidate[] = [];
  const budget = { remaining: 2_000_000 };
  const endpointMarks = new Map<string, boolean>();
  const marked = (p: Point, horizontal: boolean, maxExtension = Infinity) => {
    const key = `${p.x},${p.y},${horizontal},${maxExtension}`;
    const cached = endpointMarks.get(key);
    if (cached !== undefined) return cached;
    const found = hasEndpointMark(p, horizontal, lines, budget, maxExtension);
    endpointMarks.set(key, found);
    return found;
  };
  let needsMmConfirmation = false;
  let ambiguousUnit = false, ambiguousNumber = false, unmatched = false, unsafeReferenceRange = false;
  const matchedSpans: Segment[] = [];
  let usedCompactMarks = false, distantLabel = false, competingMarks = false;
  let needsDividerReview = false, longCrossings = false;
  const pendingNumbers: Array<{ label: Label; line: Segment; unit: "mm" | "m"; values: number[] }> = [];
  for (const label of dimensionLabels) {
    // No DN, diameter, pipe sizes, title-block ratios or prose quantities.
    const match = label.text.trim().match(/^(\d(?:[\d.,\u00a0 ]*\d)?)\s*(mm|m|metres|meters|millimetres|millimeters)?\s*$/i);
    if (!match) continue;
    const unit = /^m$|^met/i.test(match[2] ?? "") ? "m" : "mm";
    const raw = match[1].trim();
    // Construction dimensions explicitly labelled in mm conventionally use
    // comma-delimited three-digit groups for thousands (e.g. 12,000 mm).
    // Keep metre labels such as 1,500 m ambiguous: comma may be decimal or
    // grouping there, and requires independent geometrical corroboration.
    const numeric = unit === "mm" && /^[1-9]\d{0,2}(?:,\d{3})+$/.test(raw)
      ? Number(raw.replaceAll(",", ""))
      : parseDimensionNumber(raw);
    const value = numeric ?? 1;
    const mm = value * (unit === "m" ? 1000 : 1);
    const inSafeReferenceRange = Number.isFinite(mm) && mm > 0 && mm <= MAX_CALIBRATION_REFERENCE_MM;
    let matches: Segment[] = [];
    const centered: Segment[] = [];
    let ambiguousSpan: { horizontal:boolean; lo:number; hi:number } | undefined;
    for (const line of lines) {
      const dx = Math.abs(line.b.x-line.a.x), dy = Math.abs(line.b.y-line.a.y);
      const minimum = line.pairedMarks ? 2 : 30;
      const horizontal = dy < 1 && dx >= minimum, vertical = dx < 1 && dy >= minimum;
      if (!horizontal && !vertical) continue;
      const along = horizontal ? label.center.x : label.center.y;
      const lo = horizontal ? Math.min(line.a.x,line.b.x) : Math.min(line.a.y,line.b.y);
      const hi = horizontal ? Math.max(line.a.x,line.b.x) : Math.max(line.a.y,line.b.y);
      const offset = Math.abs(horizontal ? label.center.y-line.a.y : label.center.x-line.a.x);
      if (offset > 24 || along < lo+(hi-lo)*0.15 || along > hi-(hi-lo)*0.15) continue;
      const compact = line.pairedMarks && offset < 12 && Math.abs(along - (hi + lo) / 2) <= Math.min(2, (hi-lo) * 0.25);
      const witnessed = hi - lo >= 30 && marked(line.a, horizontal)
        && marked(line.b, horizontal);
      // Short perpendicular strokes may identify the ends even when the
      // ordinary witness test needs longer arms. Confirming mm does not
      // resolve a decimal separator or choose between overlapping rows.
      if (numeric === null && !match[2] && (line.pairedMarks || witnessed) &&
          !line.inferredDividers && hi-lo >= 30 && offset < 12) {
        ambiguousUnit = true;
        if (ambiguousSpan && (horizontal !== ambiguousSpan.horizontal ||
            Math.abs(lo-ambiguousSpan.lo) >= 0.1 || Math.abs(hi-ambiguousSpan.hi) >= 0.1)) {
          ambiguousNumber = true;
        }
        ambiguousSpan ??= {horizontal,lo,hi};
      }
      if (budget.remaining < 0) return { candidates: [], issue: "The relevant dimension matching exceeded its bounded comparison budget. No scale was chosen. Use a checked reference in the drawing area." };
      if (!witnessed && !compact) continue;
      if (compact) centered.push(line);
      if (!witnessed) usedCompactMarks = true;
      if (!matches.some(s => Math.abs(length(s)-length(line)) < 1 && Math.hypot(s.a.x-line.a.x,s.a.y-line.a.y) < 1)) matches.push(line);
    }
    // A continuous row carrying several distinct labels is a chain. Preserve
    // the whole span as a rival when only one printed length occupies it.
    if (matches.some(line => line.inferredDividers)) {
      matches = matches.filter(line => {
        if (line.inferredDividers) return true;
        const horizontal = Math.abs(line.a.y - line.b.y) < 1;
        const along = (p: Point) => horizontal ? p.x : p.y;
        const across = (p: Point) => horizontal ? p.y : p.x;
        const lo = Math.min(along(line.a), along(line.b));
        const hi = Math.max(along(line.a), along(line.b));
        const distinct = new Set(dimensionLabels.filter(other =>
          Math.abs(across(other.center) - across(label.center)) < 1
          && along(other.center) > lo && along(other.center) < hi
        ).map(other => along(other.center).toFixed(2)));
        if (distinct.size > 1) {
          needsDividerReview = true;
          return false;
        }
        return true;
      });
    }
    // The next row in a stack can fall inside the general 24-point window.
    // Keep ambiguity if two rows are close enough to carry this same label.
    if (matches.length > 1 && centered.length === 1) {
      needsDividerReview = true;
      matches = matches.filter(line => {
        const horizontal = Math.abs(line.a.y - line.b.y) < 1;
        const along = horizontal ? label.center.x : label.center.y;
        const midpoint = horizontal ? (line.a.x + line.b.x) / 2 : (line.a.y + line.b.y) / 2;
        return Math.abs(horizontal ? label.center.y - line.a.y : label.center.x - line.a.x) < 12
          && Math.abs(along - midpoint) <= 2;

      });
    }
    // A background grid can split a single labelled line into artificial
    // sub-spans. Prefer direct paired symbols only when the explicit length
    // and the single printed ratio corroborate them. Never discard a second
    // directly marked line or auto-save after resolving this ambiguity.
    if (matches.length > 1 && match[2] && numeric !== null && ratios.size === 1) {
      const direct = matches.filter(line => !line.inferredDividers);
      const ratio = Number([...ratios][0]);
      if (direct.length === 1 && direct[0].matchedEndSymbols && centered.includes(direct[0])
          && ratio > 0 && Math.abs(mm / length(direct[0]) / (ratio * 25.4 / 72) - 1) <= 0.001) {
        needsDividerReview = true;
        matches = direct;
      }
    }
    if (matches.length > 1) competingMarks = true;
    // A number elsewhere on the sheet (such as the address or a level)
    // is never assigned units. Only a uniquely witnessed integer is eligible.
    if (!match[2]) {
      if (!matches.length) continue;
      const shortDimension = matches[0].pairedMarks && length(matches[0]) < 12 && /^[1-9]\d$/.test(raw);
      if (matches.length !== 1 || (!shortDimension && !/^[1-9]\d{2,5}$/.test(raw))) {
        ambiguousUnit = true;
        continue;
      }
      if (!confirmMm) { needsMmConfirmation = true; continue; }
    }
    if (matches.length !== 1) {
      // Oversized numeric text without a witnessed span is not a calibration
      // dimension (for example, a title-block identifier); keep the historical
      // behavior of ignoring it. A matched out-of-range dimension is refused
      // below rather than silently skipped in favor of another reference.
      if (!matches.length && numeric !== null && !inSafeReferenceRange) continue;
      unmatched = true; if (numeric === null) ambiguousNumber = true; continue;
    }
    const line = matches[0];
    matchedSpans.push(line);
    const horizontal = Math.abs(line.a.y - line.b.y) < 1;
    // On a crowded sheet an uninterrupted wall can cross both ends of a
    // second wall. Require local endpoint evidence within two text heights
    // for an isolated reference, otherwise show it for review.
    if (denseWithoutGrid && length(line) >= 30) {
      const limit = Math.max(12, 2 * (label.height ?? 0));
      if (![line.a, line.b].every(p => marked(p, horizontal, limit))) longCrossings = true;
      if (budget.remaining < 0) return { candidates: [], issue: "Dimension matching exceeded the safe processing budget. Check a reference manually." };
    }
    if (label.crosswiseAxis === (horizontal ? "x" : "y")) needsDividerReview = true;
    const distance = Math.abs(horizontal ? label.center.y - line.a.y : label.center.x - line.a.x);
    if (distance > Math.max(12, 1.25 * (label.height ?? 0))) distantLabel = true;
    if (line.inferredDividers) needsDividerReview = true;
    if (numeric === null) {
      const raw = match[1].trim();
      if (/^[1-9]\d{0,2}[.,]\d{3}$/.test(raw)) pendingNumbers.push({ label, line, unit, values: [Number(raw.replace(",", ".")), Number(raw.replace(/[.,]/g, ""))] });
      else ambiguousNumber = true;
      continue;
    }
    if (!inSafeReferenceRange) { unsafeReferenceRange = true; continue; }
    candidates.push({ id: `dimension-${candidates.length}`, label: match[2] ? label.text : raw + " (mm confirmed)", unit, knownDistanceMm: mm,
      points: [{x:line.a.x/width,y:line.a.y/height},{x:line.b.x/width,y:line.b.y/height}], width,height });
  }
  // Only independently matched dimensions on different witnessed spans can
  // resolve a single three-digit separator. Repeated labels on the same span
  // are not independent evidence, even when their parsed readings agree.
  for (const pending of pendingNumbers) {
    const span = length(pending.line);
    const independentCandidates = candidates.filter(c => {
      if (c.label.endsWith("(mm confirmed)")) return false;
      const candidateSpan = {
        a: { x: c.points[0].x * width, y: c.points[0].y * height },
        b: { x: c.points[1].x * width, y: c.points[1].y * height },
      };
      return !sameSpan(candidateSpan, pending.line);
    });
    const scales = independentCandidates.map(c => c.knownDistanceMm / Math.hypot((c.points[1].x-c.points[0].x)*width,(c.points[1].y-c.points[0].y)*height));
    const readings = pending.values.map(value => ({
      value,
      mm: value * (pending.unit === "m" ? 1000 : 1),
    })).filter(reading => Number.isFinite(reading.mm) && reading.mm > 0 && reading.mm <= MAX_CALIBRATION_REFERENCE_MM
      && scales.length > 0 && scales.every(scale => {
        const proposedScale = reading.mm / span;
        return Math.max(scale, proposedScale) / Math.min(scale, proposedScale) <= 1.001;
      }));
    if (readings.length !== 1) { ambiguousNumber = true; continue; }
    candidates.push({ id: `dimension-${candidates.length}`, label: pending.label.text, unit: pending.unit, knownDistanceMm: readings[0].mm,
      points: [{x:pending.line.a.x/width,y:pending.line.a.y/height},{x:pending.line.b.x/width,y:pending.line.b.y/height}], width,height });
  }
  if (unsafeReferenceRange) return { candidates: [], issue: "A matched dimension exceeds the safe calibration range. No scale was chosen. Check the printed length or use guided manual calibration." };
  if (ambiguousNumber) return { candidates: [], issue: "A printed number has ambiguous grouping or decimal formatting. No scale was chosen. Check the printed dimension and enter the correct length in guided manual calibration." };
  if (unmatched) {
    // Unmatched text can be a note rather than a dimension. Keep an
    // independently verified grid reviewable only if every witnessed
    // length is in bounds, unambiguous and consistent with the grid.
    const unmarkedOnly = !competingMarks && !matchedSpans.length && !ambiguousUnit && !needsMmConfirmation;
    if (verifiedGridScales.length && !unmarkedOnly && !ambiguousUnit && !needsMmConfirmation &&
        !competingMarks && candidates.length && candidates.every(c => c.points.every(p =>
          p.x >= 0 && p.x <= 1 && p.y >= 0 && p.y <= 1))) {
      const scales = [...verifiedGridScales, ...candidates.map(c =>
        calibrationFromPrintedDimension(c,width,height).mmPerCoordinateUnit)];
      if (Math.max(...scales)/Math.min(...scales) <= 1.001) {
        return { candidates: [], issue: null, reviewReason: "Some labels have no clear endpoints. Verify the grid and any drawing warnings before saving." };
      }
    }
    return { candidates: [], unmarkedOnly, canReviewMarkedDimensions: true, issue: "A printed length could not be matched to one reliable pair of dimension endpoints. Use manual calibration; nearby text or a border is not enough." };
  }
  if (ambiguousUnit) return { candidates: [], canReviewMarkedDimensions: true, issue: "Some numeric dimensions have no explicit mm/metres unit. I cannot safely assume their units. Use the guided manual calibration." };
  if (needsMmConfirmation) return { candidates: [], needsMmConfirmation: true, canReviewMarkedDimensions: true,
    issue: "Check the units. Are unlabelled dimensions on this sheet in millimetres?" };
  if (!candidates.length) return { candidates: [], unmarkedOnly: true, issue: "No reliable printed length with two matching witness lines, ticks or arrows was found. Pipe sizes and title-block scale ratios are not dimension spans." };
  if (candidates.some(c => c.points.some(p => !(p.x >= 0 && p.x <= 1 && p.y >= 0 && p.y <= 1)))) {
    return { candidates: [], issue: "Dimension endpoints fall outside this sheet. Choose a visible reference manually." };
  }
  const scales = candidates.map(c => c.knownDistanceMm/Math.hypot((c.points[1].x-c.points[0].x)*width,(c.points[1].y-c.points[0].y)*height));
  if (Math.max(...scales)/Math.min(...scales) > 1.001) return { candidates: [], scaleConflict: true, issue: "Matched dimensions disagree beyond the 0.1% vector-rounding tolerance. This may be mixed-scale details or conflicting dimensions. Choose a known reference manually for the area you measure." };
  // Copies and parallel walls can produce matching ratios by coincidence.
  // Corroborate short spans with a real shared mark on the same axis.
  const adjacent = matchedSpans.some((a, i) => matchedSpans.slice(i+1).some(b =>
    !sameSpan(a,b) && (Math.abs(a.a.y-a.b.y) < 1) === (Math.abs(b.a.y-b.b.y) < 1)
    && [a.a,a.b].some(p => samePoint(p,b.a) || samePoint(p,b.b))));
  const repeated = matchedSpans.length > 1 && candidates.every(c => c.knownDistanceMm === candidates[0].knownDistanceMm);
  const weakDenseEvidence = denseWithoutGrid && (matchedSpans.length < 2 || distantLabel || usedCompactMarks || longCrossings);
  if (!adjacent && (repeated || (distantLabel && matchedSpans.length === 1) || weakDenseEvidence)) {
    return { candidates, issue: null, reviewReason: "Check these endpoints against another dimension before saving the scale." };
  }
  if (needsDividerReview) {
    return { candidates, issue: null, reviewReason: "Check the marked endpoints on this dimension row before using the scale." };
  }
  if (usedCompactMarks && !matchedSpans.some(line => !sameSpan(line, matchedSpans[0]))) {
    return { candidates, issue: null, reviewReason: "Check both endpoint marks. There is no second span to verify this scale." };
  }
  return { candidates, issue: null };
}

/** Explicit units do not disambiguate 6,000 or 1.500. Resolve these only
 * against independently matched explicit-unit reference geometry, never locale guesses. */
export function parseDimensionNumber(raw: string): number | null {
  if (/^\d+$/.test(raw)) return Number(raw);
  if (/^\d+\.\d+$/.test(raw)) {
    // A decimal dot is supported, but 1.500 could also be a grouped 1500.
    if (/^[1-9]\d{0,2}\.\d{3}$/.test(raw)) return null;
    return Number(raw);
  }
  if (/^\d{1,3}(?:,\d{3}){2,}$/.test(raw)) return Number(raw.replaceAll(",", ""));
  if (/^0[.,]\d+$/.test(raw)) return Number(raw.replace(",", "."));
  if (/^\d{1,3},\d{3}$/.test(raw)) return null;
  if (/^\d{1,3}(?:,\d{3})+\.\d+$/.test(raw)) return Number(raw.replaceAll(",", ""));
  if (/^\d{1,3}(?:\.\d{3})+,\d+$/.test(raw)) return Number(raw.replaceAll(".", "").replace(",", "."));
  if (/^\d{1,3}(?:[ \u00a0]\d{3})+(?:[.,]\d+)?$/.test(raw)) return Number(raw.replace(/[ \u00a0]/g, "").replace(",", "."));
  if (/^\d+,\d{1,2}$/.test(raw)) return Number(raw.replace(",", "."));
  return null;
}

export function rankCalibrationCandidates(candidates: DimensionCandidate[]): DimensionCandidate[] {
  return candidates.filter(candidate => !candidate.verificationOnly).sort((a,b) =>
    Number(a.id.startsWith("grid-")) - Number(b.id.startsWith("grid-"))
    || b.knownDistanceMm - a.knownDistanceMm);
}

export function calibrationFromPrintedDimension(
  candidate: DimensionCandidate,
  renderedWidth: number,
  renderedHeight: number,
): PrintedDimensionCalibration {
  if (candidate.verificationOnly) {
    throw new Error("This dimension checks the scale. Use a longer reference to save it.");
  }
  if (![renderedWidth, renderedHeight, candidate.knownDistanceMm].every(Number.isFinite)
    || renderedWidth <= 0 || renderedHeight <= 0 || candidate.knownDistanceMm <= 0) {
    throw new Error("A detected dimension and valid rendered page dimensions are required");
  }
  const [a, b] = candidate.points;
  const dx = (b.x - a.x) * renderedWidth;
  const dy = (b.y - a.y) * renderedHeight;
  const coordinateLength = Math.hypot(dx, dy);
  if (!Number.isFinite(coordinateLength) || coordinateLength <= 0) {
    throw new Error("The matched printed dimension has no usable endpoint span");
  }
  return {
    sourcePoint1X: a.x * renderedWidth,
    sourcePoint1Y: a.y * renderedHeight,
    sourcePoint2X: b.x * renderedWidth,
    sourcePoint2Y: b.y * renderedHeight,
    coordinateSpaceWidth: renderedWidth,
    coordinateSpaceHeight: renderedHeight,
    knownDistanceMm: candidate.knownDistanceMm,
    mmPerCoordinateUnit: candidate.knownDistanceMm / coordinateLength,
    sourceMethod: "printed_dimension_auto",
    sourceLabel: candidate.label,
  };
}

type MarkedReference = {
  candidate: DimensionCandidate;
  horizontal: boolean;
  mmPerPoint: number;
  symbolPair: boolean;
  line: Segment;
};

// Verify a printed overall against two neighbouring parts on another
// parallel row. Do not join parts from different rows or count a repeated
// overall as an independent measurement. Coordinates are PDF points.
function checkedTotals(anchors: MarkedReference[], horizontal: boolean) {
  const along = horizontal ? "x" : "y";
  const across = horizontal ? "y" : "x";
  const spans = anchors.filter(ref => ref.horizontal === horizontal).map(({line, candidate}) => ({
    start: Math.min(line.a[along], line.b[along]),
    end: Math.max(line.a[along], line.b[along]),
    row: (line.a[across] + line.b[across]) / 2,
    candidate,
  }));
  const aligned = (a: number, b: number) => Math.abs(a-b) <= 0.5;
  return spans.filter(total => spans.some(left => {
    const separation = Math.abs(total.row-left.row);
    if (separation < 3 || separation > 32 || !aligned(left.start, total.start)
        || left.end >= total.end - 0.5) return false;
    return spans.some(right => aligned(right.row, left.row) && aligned(right.start, left.end)
      && aligned(right.end, total.end)
      && Math.abs(left.candidate.knownDistanceMm + right.candidate.knownDistanceMm
        - total.candidate.knownDistanceMm) < 0.5);
  })).map(span => span.candidate);
}

// A corner or a wall crossing is not an open arrow. Its two diagonal
// wings must meet at the tip and extend to the same side of the tip.
function hasArrowTip(tip: Point, horizontal: boolean, lines: Segment[], budget: { remaining: number }) {
  const along = horizontal ? "x" : "y", across = horizontal ? "y" : "x";
  let positive = 0, negative = 0;
  for (const {a,b} of lines) {
    if (--budget.remaining < 0) return false;
    const tail = samePoint(a,tip) ? b : samePoint(b,tip) ? a : undefined;
    if (!tail) continue;
    const run = tail[along]-tip[along], rise = tail[across]-tip[across];
    if (Math.abs(run) < 2 || Math.abs(run) > 12 || Math.abs(rise) < 1 || Math.abs(rise) > 8) continue;
    const wing = rise > 0 ? 1 : 2;
    if (run > 0) positive |= wing;
    else negative |= wing;
    if (positive === 3 || negative === 3) return true;
  }
  return false;
}

// When surrounding text prevents the ordinary matcher from deciding,
// require independently marked spans plus the physical scale of the PDF.
function reviewMarkedDimensions(labels: Label[], lines: Segment[], width: number, height: number,
  nominalRatio: number, spotLevels?: Set<Point>): DetectionResult | undefined {
  // A clean perpendicular crossing at each end can contradict a ticked
  // reference. It cannot establish a scale here: walls can also cross.
  const marked = lines.filter(line => !line.inferredDividers &&
    (line.pairedMarks || (length(line) >= 30 && (Math.abs(line.a.y-line.b.y) < 1 || Math.abs(line.a.x-line.b.x) < 1))));
  const arrowBudget = { remaining: 2_000_000 };
  const arrows = new Map<Segment,boolean>();
  const references: MarkedReference[] = [];
  const labelled = new Set<Segment>();
  const displaced = new Set<MarkedReference>();
  let ambiguous = false;
  let hasSpotLevel = false;
  const nominalMmPerPoint = nominalRatio * 25.4 / 72;
  for (const label of labels) {
    const reading = label.text.trim().match(/^(\d(?:[\d.,\u00a0 ]*\d)?)\s*(mm|m|metres|meters|millimetres|millimeters)?$/i);
    if (!reading) continue;
    // Use position and end marks to resolve the span, before inspecting
    // whether its scale agrees. A disagreement must remain visible.
    const matches = marked.flatMap(line => {
      const {a,b} = line;
      const horizontal = Math.abs(a.y-b.y) < 1;
      const along = horizontal ? "x" : "y";
      const across = horizontal ? "y" : "x";
      if (label.crosswiseAxis === along) return [];
      const shift = Math.abs((a[along]+b[along])/2-label.center[along]);
      const centered = shift <= 2;
      // Match the ordinary detector's central 70% window for conflict
      // checks. Only a centred number can supply an overall or part.
      if (!centered && shift > length(line)*0.35) return [];
      const offset = Math.abs((a[across]+b[across])/2-label.center[across]);
      if (offset > Math.min(12, 2 * (label.height ?? 6))) return [];
      const distant = shift > Math.min(12, length(line)*0.25);
      if (distant && !reading[2] && offset > (label.height ?? 6)) return [];
      // An open arrow is made of opposing strokes meeting at the tip.
      // It can veto a scale even though it isn't a dot or diagonal tick.
      if (!line.pairedMarks) {
        if (!arrows.has(line)) arrows.set(line, hasArrowTip(a,horizontal,lines,arrowBudget)
          && hasArrowTip(b,horizontal,lines,arrowBudget));
        if (!arrows.get(line)) return [];
      }
      return [{line, horizontal, offset, centered, distant}];
    }).sort((a,b)=>Number(b.centered)-Number(a.centered) || Number(a.distant)-Number(b.distant) || a.offset-b.offset);
    if (arrowBudget.remaining < 0) return undefined;
    const first = matches[0];
    if (!first) continue;
    if (matches.some(other => other.centered === first.centered && other.distant === first.distant && !sameSpan(other.line, first.line)
        && other.offset - first.offset < 2)) {
      ambiguous = true;
      continue;
    }
    const metres = /^m$|^met/i.test(reading[2] ?? "");
    const raw = reading[1];
    const groupedMm = !metres && /^[1-9]\d{0,2}(?:,\d{3})+$/.test(raw);
    const value = groupedMm ? Number(raw.replaceAll(",", "")) : parseDimensionNumber(raw);
    // A level symbol beside an offset decimal does not measure the
    // horizontal line above it. Never discard an actual marked pair.
    if (value === null && !reading[2] && spotLevels?.has(label.center) &&
        matches.every(({line, horizontal, centered}) => horizontal && !centered &&
          line.pairedMarks && !line.matchedEndSymbols &&
          Math.abs(Math.min(line.a.x,line.b.x) - Math.min(first.line.a.x,first.line.b.x)) < 0.1 &&
          Math.abs(Math.max(line.a.x,line.b.x) - Math.max(first.line.a.x,first.line.b.x)) < 0.1 &&
          !hasArrowTip(line.a, true, lines, arrowBudget) && !hasArrowTip(line.b, true, lines, arrowBudget))) {
      if (arrowBudget.remaining < 0) return undefined;
      hasSpotLevel = true;
      continue;
    }
    if (value === null || value <= 0) return undefined;
    const mm = metres ? value * 1000 : value;
    if (!reading[2] && mm < 100 && !(first.line.matchedEndSymbols && length(first.line) < 12 && /^[1-9]\d$/.test(raw))) continue;
    if (mm > MAX_CALIBRATION_REFERENCE_MM) return { candidates: [], issue: "A marked dimension exceeds the safe calibration range." };
    const mmPerPoint = mm / length(first.line);
    const {a,b} = first.line;
    if ([a,b].some(p=>p.x<0 || p.x>width || p.y<0 || p.y>height)) return undefined;
    const ref: MarkedReference = { horizontal:first.horizontal, mmPerPoint, line:first.line,
      symbolPair: first.centered && !!first.line.matchedEndSymbols && (!!reading[2] || groupedMm || /^[1-9]\d+$/.test(raw)), candidate: {
      id: "marked-" + references.length, label: label.text, unit: metres ? "m" : "mm", knownDistanceMm: mm, width, height,
      points:[{x:a.x/width,y:a.y/height},{x:b.x/width,y:b.y/height}],
    } };
    if (first.distant) displaced.add(ref);
    else labelled.add(first.line);
    references.push(ref);
  }
  // Only long references can be saved. A distant annotation does not
  // replace an existing local label on the same line.
  const unique = references.filter(r => !displaced.has(r) || !labelled.has(r.line));
  const long = unique.filter(ref => length(ref.line) >= 30);
  const anchors = long.filter(ref => ref.symbolPair);
  const twoAxes = anchors.some(ref=>ref.horizontal) && anchors.some(ref=>!ref.horizontal);
  const symbols = unique.filter(ref=>ref.symbolPair);
  // Only a separate chain of vertical heights may be reviewed in this
  // case. A spot elevation must never unlock an automatic save.
  if (hasSpotLevel && symbols.some(ref => ref.horizontal)) return undefined;
  const anchorScales = [nominalMmPerPoint, ...long.map(ref=>ref.mmPerPoint)];
  const shortConflict = unique.some(({candidate, mmPerPoint}) => {
    const span = candidate.knownDistanceMm / mmPerPoint;
    if (span >= 30) return false;
    // Use the same bounded CAD rounding allowance as the verified-grid
    // review path, after both long axes have independently corroborated.
    const expectedSpan = candidate.knownDistanceMm / nominalMmPerPoint;
    return Math.abs(span - expectedSpan) > 0.06 ||
      Math.max(span, expectedSpan) / Math.min(span, expectedSpan) > 1.006;
  });
  if (!anchors.length) return undefined;
  if (shortConflict || Math.max(...anchorScales)/Math.min(...anchorScales) > 1.001) {
    return { candidates: [], scaleConflict: true, issue: "Clearly marked dimensions disagree. Check the scale manually." };
  }
  if (twoAxes && !ambiguous) {
    const horizontal = checkedTotals(anchors, true);
    const vertical = checkedTotals(anchors, false);
    if (horizontal.length && vertical.length) {
      return { candidates: [...horizontal, ...vertical], issue: null };
    }
  }
  if (!twoAxes) {
    if (ambiguous) return undefined;
    // Site plans may only have short dimensions across the narrow axis.
    // Require two independent marks on that axis and two long references.
    const shortAcross = symbols.filter(ref=>ref.horizontal !== anchors[0].horizontal);
    const acrossChecks = shortAcross.some((first,i)=>shortAcross.slice(i+1).some(second=>
      first.candidate.knownDistanceMm !== second.candidate.knownDistanceMm &&
      ![first.line.a,first.line.b].some(a=>[second.line.a,second.line.b].some(b=>samePoint(a,b)))));
    // Elevations often give a continuous chain of heights alone. Check
    // three different printed lengths with two shared, collinear marks.
    const checkedChain = new Set<MarkedReference>();
    for (const middle of symbols) {
      const along = middle.horizontal ? "x" : "y";
      const [start,end] = [middle.line.a,middle.line.b].sort((a,b)=>a[along]-b[along]);
      const left: MarkedReference[] = [], right: MarkedReference[] = [];
      for (const ref of symbols) {
        if (ref.horizontal !== middle.horizontal || ref.candidate.knownDistanceMm === middle.candidate.knownDistanceMm) continue;
        const [a,b] = [ref.line.a,ref.line.b].sort((p,q)=>p[along]-q[along]);
        if (samePoint(b,start)) left.push(ref);
        if (samePoint(a,end)) right.push(ref);
      }
      for (const before of left) {
        for (const after of right) {
          if (before.candidate.knownDistanceMm === after.candidate.knownDistanceMm) continue;
          const longLinks = [before,middle,after].filter(ref=>anchors.includes(ref));
          if (longLinks.length >= 2) longLinks.forEach(ref=>checkedChain.add(ref));
        }
      }
    }
    const separateAnchors = anchors.some((a,i)=>anchors.slice(i+1).some(b=>
      a.candidate.knownDistanceMm !== b.candidate.knownDistanceMm && !sameSpan(a.line,b.line)));
    const checkedAcross = acrossChecks && separateAnchors;
    if (!checkedAcross && !checkedChain.size) return undefined;
    return { candidates: anchors.filter(ref=>checkedAcross || checkedChain.has(ref)).map(ref=>ref.candidate), issue:null,
      reviewReason: checkedAcross
        ? "Long dimensions agree with shorter marks across the drawing. Check both endpoints before saving."
        : "A chain of marked dimensions agrees with the printed scale in one direction. Check both endpoints and verify the other direction separately." };
  }
  const candidates = anchors.map(ref=>ref.candidate);
  return { candidates, issue: null,
    reviewReason: "Marked dimensions agree in both directions. Verify both endpoints before saving the scale." };
}

type PdfTextItem = Awaited<ReturnType<PDFPageProxy["getTextContent"]>>["items"][number];

const lengthSuffix = /^(?:m|mm|metres?|meters?|millimetres?|millimeters?)\b/i;

// A CAD callout may be split into "200", "mm" and "PIT DEPTH".
// Require a local text block. PDF content order alone is not spatial evidence.
function startsDepthNote(items: PdfTextItem[], index: number) {
  const first = items[index];
  if (!("str" in first) || !/^\s*\d+\s*(?:mm)?\s*$/i.test(first.str)) return false;
  const height = first.height;
  if (!(height > 0) || first.transform[0] <= 0 || Math.abs(first.transform[1]) > height * 0.01) return false;
  let phrase = first.str.trim();
  let last = first;
  for (const next of items.slice(index + 1, index + 7)) {
    if (!("str" in next)) break;
    if (!next.str.trim()) continue;
    if (next.fontName !== first.fontName || Math.abs(next.height - height) > height * 0.2 ||
        next.transform[0] <= 0 || Math.abs(next.transform[1]) > height * 0.01) break;
    const gap = next.transform[4] - last.transform[4] - last.width;
    const rise = Math.abs(next.transform[5] - last.transform[5]);
    const inline = !last.hasEOL && rise <= height * 0.15 && gap >= -height * 0.1 && gap <= height * 0.6;
    const stacked = /^\d+\s*mm$/i.test(phrase) && rise >= height * 0.85 && rise <= height * 1.6 &&
      Math.abs(next.transform[4] + next.width / 2 - (first.transform[4] + last.transform[4] + last.width) / 2) <= height * 0.5;
    if (!inline && !stacked) break;
    phrase += " " + next.str.trim();
    if (/^\d+\s*mm\s+(?:\w+\s+)?depth\b/i.test(phrase)) return true;
    if (!/^\d+\s*mm(?:\s+[a-z]+)?$/i.test(phrase)) break;
    last = next;
  }
  return false;
}

function isAreaText(base: PdfTextItem | undefined, exponent: PdfTextItem | undefined) {
  // CAD PDFs may encode the ² in m² as a separate raised text run.
  if (!base || !exponent || !("str" in base) || !("str" in exponent)
      || base.hasEOL || !/^\s*\d[\d., ]*\s*m\s*$/i.test(base.str)
      || exponent.str.trim() !== "2" || base.fontName !== exponent.fontName
      || exponent.height < base.height * 0.4 || exponent.height > base.height * 0.85) return false;
  const angle = Math.atan2(base.transform[1], base.transform[0]);
  const cos = Math.cos(angle), sin = Math.sin(angle);
  const dx = exponent.transform[4] - base.transform[4], dy = exponent.transform[5] - base.transform[5];
  const gap = dx * cos + dy * sin - base.width;
  const rise = dy * cos - dx * sin;
  const exponentAngle = Math.atan2(exponent.transform[1], exponent.transform[0]);
  return Math.cos(angle - exponentAngle) > 0.999
    && Math.abs(gap) <= base.height * 0.2
    && rise >= base.height * 0.15 && rise <= base.height * 0.8;
}

type SheetFrame = Pick<ReturnType<PDFPageProxy["getViewport"]>, "width" | "height" | "transform">;

// A PDF /Rotate entry moves the printed top grid to a side or the bottom
// of the screen. Work in the paper frame once, then turn the two measured
// points back into the viewer's frame. This keeps crop offsets and UserUnit.
function paperFrame(display: SheetFrame, items: PdfTextItem[]) {
  let {width, height, transform: matrix} = display;
  const [a,b,c,d] = matrix;
  const turns = a === 0 && d === 0 && Math.abs(b) === Math.abs(c) && b !== 0
    ? (b > 0 ? 1 : 3) : b === 0 && c === 0 && a < 0 && Math.abs(d) === -a ? 2 : 0;
  if (!turns || !items.some(item => "str" in item && /^1\s*:\s*\d+\s+at\s+A[0-4]$/i.test(item.str.trim())
      && item.transform[0] > 0 && Math.abs(item.transform[1]) < item.transform[0] * 0.01)) return null;
  for (let i = 0; i < turns; i++) {
    const [xx,xy,yx,yy,tx,ty] = matrix;
    matrix = [xy, -xx, yy, -yx, ty, width - tx];
    [width,height] = [height,width];
  }
  function toDisplay({x,y}: Point) {
    for (let i = 0; i < turns; i++) [x,y] = [1-y,x];
    return { x, y };
  }
  return { viewport: {width, height, transform: matrix}, toDisplay };
}

export async function detectPageDimensions(page: PDFPageProxy, signal?: AbortSignal, confirmMm = false): Promise<DetectionResult> {
  // Separate operator list intent avoids the display list's Path2D mutation.
  const [text, operators] = await Promise.all([page.getTextContent(), page.getOperatorList({ intent: "print" })]);
  signal?.throwIfAborted();
  if (operators.fnArray.length > MAX_PAGE_OPERATORS || text.items.length > 20_000) return { candidates: [], issue: "This page is too complex for the bounded vector detector. Use guided manual calibration." };
  const display = page.getViewport({ scale: 1 });
  const paper = paperFrame(display, text.items);
  const result = await detectInFrame(text, operators, paper?.viewport ?? display, signal, confirmMm);
  if (!paper || !result.candidates.length) return result;
  return { ...result, candidates: result.candidates.map(c => ({
    ...c, width: display.width, height: display.height,
    points: [paper.toDisplay(c.points[0]), paper.toDisplay(c.points[1])],
  })) };
}

async function detectInFrame(text: Awaited<ReturnType<PDFPageProxy["getTextContent"]>>,
  operators: Awaited<ReturnType<PDFPageProxy["getOperatorList"]>>, viewport: SheetFrame,
  signal: AbortSignal | undefined, confirmMm: boolean): Promise<DetectionResult> {
  const labels: Label[] = [];
  const levelLabels = new Map<Point,{left:number; height:number}>();
  // PDF content order need not match reading order. A suffix can precede
  // its number or be separated from it by text elsewhere on the sheet.
  const unitStarts = text.items.flatMap(item => "str" in item && lengthSuffix.test(item.str.trim())
    ? [{x:item.transform[4], y:item.transform[5]}] : []);
  for (const [index, item] of text.items.entries()) {
    if (!("str" in item)) continue;
    const previous = text.items[index - 1], next = text.items[index + 1];
    if (isAreaText(item, next) || isAreaText(previous, item)) continue;
    const m = item.transform, angle = Math.atan2(m[1],m[0]);
    const center = {x:m[4]+Math.cos(angle)*item.width/2-Math.sin(angle)*item.height/2,
      y:m[5]+Math.sin(angle)*item.width/2+Math.cos(angle)*item.height/2};
    // Horizontal drafting text may label either axis. Vertical text across a
    // horizontal line needs review. Rotate that test with the source page.
    const crosswiseAxis: Label["crosswiseAxis"] = Math.abs(m[1]) > Math.abs(m[0])
      ? (Math.abs(viewport.transform[0]) > Math.abs(viewport.transform[1]) ? "x" : "y") : undefined;
    const position = transform(viewport.transform,center);
    const unit = viewport.transform[0];
    if (unit > 0 && m[0] > 0 && Math.abs(m[1]) < 0.01*m[0] && /^[1-9]\d{0,2}\.\d{3}$/.test(item.str.trim()) &&
        item.width > 0 && item.height*unit >= 3 && item.height*unit <= 10 &&
        levelLabels.size < 200 && unitStarts.length <= 200 &&
        !unitStarts.some(p => Math.abs(p.y-m[5]) <= item.height*0.5 && Math.abs(p.x-m[4]-item.width) <= item.height)) {
      levelLabels.set(position, {left:position.x-item.width*unit/2, height:item.height*unit});
    }
    labels.push({text:item.str,height:item.height,crosswiseAxis,center:position,
      depthNote:startsDepthNote(text.items,index)});
  }
  if (!labels.some(l => l.text.trim())) return { candidates: [], issue: "This page has no readable embedded PDF text. Scanned/image plans are not recognized by this vector detector. Use guided manual calibration." };
  // A unitless CAD chain is independently checked against the physical PDF
  // sheet, stated ratio and adjacent spans in gridDimensions. Never infer
  // units from an isolated number or a title block alone.
  const notes = labels.map(l => l.text.trim()).join(" ").replace(/[-‐‑‒–—]/g," ").replace(/\s+/g," ");
  if (/\b(?:not\s+to\s+scale|N\s*\.\s*T\s*\.\s*S|NTS)\b/i.test(notes)) {
    return { candidates: [], issue: "This page is marked not-to-scale. Use a checked reference in the drawing area." };
  }
  // PDF.js can split "1 :" and "50" into different runs. Check the joined
  // notes before any grid return, even when internal geometry is unavailable.
  const ratios = Array.from(notes.matchAll(/\b1\s*:\s*(\d+(?:\.\d+)?)\b/g), m => Number(m[1]));
  if (new Set(ratios).size > 1) return { candidates: [], issue: "This page declares different detail scales. Use a manual reference in the area you measure." };
  const warning = /\b(?:do not scale|must not be scaled|not for construction|verify (?:all )?dimensions on site|dimensions to be verified on site)\b/i.test(notes);
  const metric = /\b(?:all )?dimensions (?:are )?in (?:mm|millimetres|millimeters)\b/i.test(notes);
  const otherUnits = /\b(?:dimensions (?:are )?in (?:m|metres?|meters?|cm|centimetres?|centimeters?|feet|ft|inch(?:es)?)|imperial)\b/i.test(notes);
  // PDF.js can separate the suffix from a measured number. Check standalone
  // dimensions rather than matching the minutes/seconds in a survey bearing.
  const unsupportedUnit = /^(?:in(?:ch(?:es)?)?\.?|ft\.?|feet|foot|cm|centimetres?|centimeters?|["'′″’”])$/i;
  const runs = labels.filter(l => l.text.trim());
  const mixedUnits = runs.some(({text}, i) => {
    const match = text.trim().match(/^\d[\d., /]*([^\d., /].*)?$/);
    if (!match) return false;
    const suffix = match[1] ?? runs[i+1]?.text.trim();
    if (!match[1] && suffix && /^['′"″]$/.test(suffix)) {
      // Some CAD exports draw the degree sign as a smaller raised zero.
      // Keep the entire degrees/minutes/seconds sequence together.
      const start = /^['′]$/.test(suffix) ? i-2 : i-4;
      const part = (n:number) => runs[start+n]?.text.trim() ?? "";
      if (/^\d{1,3}$/.test(part(0)) && Number(part(0)) < 360 &&
          (part(1) === "°" || (part(1) === "0" && (runs[start+1].height ?? 0) < 0.85*(runs[start].height ?? 0))) &&
          /^[0-5]?\d$/.test(part(2)) && /^['′]$/.test(part(3)) &&
          /^[0-5]?\d$/.test(part(4)) && /^["″]$/.test(part(5))) return false;
    }
    return !!suffix && (unsupportedUnit.test(suffix) || /^['′’]\s*\d/.test(suffix));
  });
  if (mixedUnits) {
    return { candidates: [], issue: "This sheet includes other length units. Check a known dimension manually before measuring." };
  }
  const paper = isoPaperIndex(viewport.width,viewport.height);
  for (const note of notes.matchAll(/\b1\s*:\s*\d+(?:\.\d+)?\s*(?:at|@|for|on)\s*A\s*(\d)\b/gi)) {
    if (Number(note[1]) !== paper) {
      return { candidates: [], issue: "The printed scale refers to a different paper size. Check a known dimension on this sheet." };
    }
  }
  const grid = await gridDimensions(operators, viewport.transform, viewport.width, viewport.height, labels, signal);
  if (grid.length && otherUnits) {
    return { candidates: [], issue: "Sheet units conflict with the grid. Check a known length." };
  }
  const {width,height} = viewport;
  if (grid.some(({a,b}) => [a,b].some(p => !(p.x >= 0 && p.x <= width && p.y >= 0 && p.y <= height)))) {
    return { candidates: [], issue: "The grid extends outside this sheet. Check a visible dimension manually." };
  }
  const gridCandidates: DimensionCandidate[] = grid.sort((a,b)=>b.mm-a.mm).map(({a,b,mm},i)=>({
    id: "grid-"+i, label: mm+" mm (grid checked)", unit:"mm", knownDistanceMm:mm, width, height,
    points:[{x:a.x/width,y:a.y/height},{x:b.x/width,y:b.y/height}]
  }));
  const gridScales = gridCandidates.map(c => calibrationFromPrintedDimension(c,width,height).mmPerCoordinateUnit);
  const gridFallback: DetectionResult | undefined = gridCandidates.length ? {
    issue: null, candidates: gridCandidates,
    ...(warning ? {reviewReason:"Drawing warning. Verify the marked dimension before using this scale."} : {}),
  } : undefined;

  // Only the exact labels verified by the grid have independently established
  // units. A repeated number elsewhere on the plan still needs its own marks.
  const gridLabels = new Set(grid.map(span => span.label));
  const internalLabels = labels.filter(label => !gridLabels.has(label));
  const numericLabels = internalLabels.filter(l => /^\s*\d(?:[\d.,\u00a0 ]*\d)?\s*(?:mm|m|metres|meters|millimetres|millimeters)?\s*$/i.test(l.text));
  const centers = numericLabels.map(l => l.center);
  const geometry = await dimensionGeometry(operators, viewport.transform, centers, signal,
    !gridFallback && ratios[0] > 0 && !warning && !otherUnits ? levelLabels : undefined);
  if (geometry.issue && gridFallback) {
    const chains = await crowdedDimensionRows(operators, viewport.transform, numericLabels, signal);
    const recovered: DimensionCandidate[] = [];
    const scale = [...gridScales].sort((a,b) => a-b)[Math.floor(gridScales.length / 2)];
    const hasMarkedChain = chains.some(chain => chain.length >= 3 && chain.every(span => span.marked)
      && chain.filter(({a,b}) => length({a,b}) >= 30).length >= 2);
    let needsMmConfirmation = false;
    const strictScales = [...gridScales];
    for (const chain of chains) {
      const anchors = chain.filter(({a,b}) => length({a,b}) >= 30);
      const corroborated = chain.length >= 3 && anchors.length >= 2
        && (!hasMarkedChain || chain.every(span => span.marked));
      for (const {a,b,text,marked,atStrokeEnds,directWitnesses} of chain) {
        // Bare intersections are common in dense linework. A span
        // terminating at both witnesses can still veto a proposal once
        // its units are printed, declared on the sheet or confirmed.
        const explicitUnits = /[a-z]$/i.test(text.trim());
        const checkedWitnesses = (explicitUnits && atStrokeEnds) || ((metric || confirmMm) && directWitnesses);
        if (hasMarkedChain && !marked && !checkedWitnesses) continue;
        const reading = text.trim().match(/^([1-9]\d{1,5})\s*(mm)?$/i);
        if (!reading) return { candidates: [], issue: "Check the units and formatting of the internal dimension row manually." };
        if (!reading[2] && !metric && !confirmMm) needsMmConfirmation = true;
        const mm = Number(reading[1]);
        const span = Math.hypot(b.x-a.x,b.y-a.y);
        const ratio = mm/span;
        // Quantised CAD marks can round by 0.03 pt per endpoint. Only a
        // short link between checked marks in a corroborated review row
        // may use that absolute allowance. Long anchors stay within 0.1%.
        const rounded = corroborated && span < 30 && Math.abs(span-mm/scale) <= 0.06 &&
          Math.max(scale,ratio)/Math.min(scale,ratio) <= 1.006;
        // Some CAD exports quantise geometry in coarse increments. Permit
        // that error only in review, with two endpoint symbols and grid
        // corroboration. Use long spans for the saved scale.
        const quantised = marked && Math.abs(span - mm / scale) <= 0.13
          && Math.max(scale, ratio) / Math.min(scale, ratio) <= (span >= 30 ? 1.003 : 1.02);
        if (!rounded && !quantised) strictScales.push(ratio);
        if (Math.max(...strictScales)/Math.min(...strictScales) > 1.001) {
          return { candidates: [], scaleConflict:true, issue:"The internal dimension row disagrees with the grid. Check the scale manually." };
        }
        if ([a,b].some(p => !(p.x >= 0 && p.x <= width && p.y >= 0 && p.y <= height))) {
          return { candidates: [], issue:"The dimension row extends outside the sheet." };
        }
        // Use the same long anchors that qualified this crowded row.
        // A rounded short link can corroborate its neighbours but must
        // never become the page scale via "Choose other".
        if (corroborated && span >= 30) recovered.push({ id:"row-"+recovered.length, label:text, unit:"mm",
          knownDistanceMm:mm, width,height, points:[{x:a.x/width,y:a.y/height},{x:b.x/width,y:b.y/height}] });
      }
    }
    if (recovered.length && needsMmConfirmation) {
      return { candidates: [], needsMmConfirmation: true, issue: "Are the unlabelled dimensions on this sheet in millimetres?" };
    }
    if (recovered.length) return { candidates:[...recovered,...gridCandidates], issue:null,
      reviewReason: (warning ? "Drawing warning. " : "") + "Only marked rows were checked against the grid. Verify both endpoints before saving." };
  }
  if (geometry.issue) return gridFallback
    ? { ...gridFallback, reviewReason: "Internal dimensions could not be checked. Verify the grid reference before saving." }
    : { candidates: [], issue: geometry.issue };
  const result = matchDimensions(internalLabels, geometry.lines, width, height, confirmMm || (metric && !otherUnits),
    !grid.length && operators.fnArray.length > 100_000, gridScales);
  // A ratio embedded in an identifier or a document reference is not a
  // scale declaration. Keep the joined checks above for split warnings.
  const printedScale = labels.some(l =>
    /^(?:scale\s*:?\s*)?1\s*:\s*\d+(?:\.\d+)?(?:\s*(?:at|@|for|on)\s*A\s*\d)?$/i.test(l.text.trim()));
  if (!gridFallback && result.canReviewMarkedDimensions && !otherUnits && !warning &&
      !/\b(?:detail|inset)\b/i.test(notes) && ratios[0] > 0 && printedScale) {
    const markedReview = reviewMarkedDimensions(numericLabels, geometry.lines, width, height, ratios[0], geometry.spotLevels);
    if (markedReview) return markedReview;
  }
  if (gridFallback && !result.candidates.length && result.reviewReason) {
    return { ...gridFallback, reviewReason:result.reviewReason };
  }
  if (!result.candidates.length) return result.unmarkedOnly && gridFallback ? gridFallback : result;
  if (gridFallback) {
    const mmPerPoint = (candidate: DimensionCandidate) =>
      calibrationFromPrintedDimension(candidate, width, height).mmPerCoordinateUnit;
    const references = [...result.candidates, ...gridCandidates].map(mmPerPoint);
    if (Math.max(...references) / Math.min(...references) > 1.001) {
      return { candidates: [], issue: "The marked dimensions disagree with the grid scale. Check a reference manually." };
    }
    const endpoints = (candidate: DimensionCandidate) => ({
      a: {x:candidate.points[0].x*width,y:candidate.points[0].y*height},
      b: {x:candidate.points[1].x*width,y:candidate.points[1].y*height},
    });
    const internal = result.candidates.filter(candidate =>
      !gridCandidates.some(gridCandidate => sameSpan(endpoints(candidate), endpoints(gridCandidate))));
    if (!internal.length) return gridFallback;
    // Check every matched link against the grid above. A short link must
    // still veto a conflicting scale, even when its endpoints are too
    // close together to make it a good calibration reference.
    result.candidates = [
      ...internal.map(candidate => length(endpoints(candidate)) < 30
        ? { ...candidate, verificationOnly: true }
        : candidate),
      ...gridCandidates,
    ];
  }
  const first = result.candidates.find(candidate => !candidate.verificationOnly);
  if (!first) return { candidates: [], issue: "No suitable scale reference was found. Check a known dimension manually." };
  const measured = calibrationFromPrintedDimension(first,first.width,first.height).mmPerCoordinateUnit;
  if (warning || otherUnits || /\b(?:detail|inset)\b/i.test(notes) ||
      ratios.some(r => Math.abs(measured/(r*25.4/72)-1) > .005)) {
    result.reviewReason = "Check the marked dimension. The sheet has a warning, detail or conflicting scale information.";
  }
  return result;
}
