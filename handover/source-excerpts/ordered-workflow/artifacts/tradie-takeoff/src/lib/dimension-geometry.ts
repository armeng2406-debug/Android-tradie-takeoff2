import type { PDFPageProxy } from "pdfjs-dist";
import type { Point } from "./plan-capture";

export type Segment = { a: Point; b: Point; pairedMarks?: boolean; matchedEndSymbols?: boolean; inferredDividers?: boolean };
type Operators = Awaited<ReturnType<PDFPageProxy["getOperatorList"]>>;
export const MAX_PAGE_OPERATORS = 400_000;
const MAX_COMMANDS = 100_000;
const MAX_CROWDED_COMMANDS = 2_000_000;
const MAX_RETAINED = 4000;
const identity = [1, 0, 0, 1, 0, 0];
const multiply = (a: number[], b: number[]) => [
  a[0]*b[0]+a[2]*b[1], a[1]*b[0]+a[3]*b[1],
  a[0]*b[2]+a[2]*b[3], a[1]*b[2]+a[3]*b[3],
  a[0]*b[4]+a[2]*b[5]+a[4], a[1]*b[4]+a[3]*b[5]+a[5],
];
const transform = (m: number[], x: number, y: number): Point =>
  ({ x: m[0]*x+m[2]*y+m[4], y: m[1]*x+m[3]*y+m[5] });
const pause = () => new Promise<void>(resolve => setTimeout(resolve, 0));

// PDF.js packs a circle as a move followed by four cubic quarter arcs.
// Match the endpoints and tangent controls after applying the PDF transform.
function circularMark(data: ArrayLike<number>, matrix: number[]): Point | null {
  if (data.length !== 31 && !(data.length === 32 && data[31] === 3)) return null;
  if (data[0] !== 0 || data[3] !== 2 || data[10] !== 2 || data[17] !== 2 || data[24] !== 2) return null;
  const point = (i: number) => transform(matrix, data[i], data[i + 1]);
  const start = point(1), opposite = point(15);
  const center = { x: (start.x + opposite.x) / 2, y: (start.y + opposite.y) / 2 };
  const radius = Math.hypot(start.x - center.x, start.y - center.y);
  if (!(radius >= 0.5 && radius <= 3)) return null;
  const near = (a: Point, b: Point) => Math.hypot(a.x - b.x, a.y - b.y) <= radius * 0.08;
  const quarter = point(8);
  const dx = start.x - center.x, dy = start.y - center.y;
  const direction = (quarter.x - center.x) * dy > (quarter.y - center.y) * dx ? -1 : 1;
  let a = start;
  for (let i = 4; i <= 25; i += 7) {
    const b = {
      x: center.x - direction * (a.y - center.y),
      y: center.y + direction * (a.x - center.x),
    };
    const control = (from: Point, toward: Point) => ({
      x: from.x + 0.552285 * (toward.x - center.x),
      y: from.y + 0.552285 * (toward.y - center.y),
    });
    if (!near(point(i), control(a, b)) || !near(point(i + 2), control(b, a)) || !near(point(i + 4), b)) return null;
    a = b;
  }
  return center;
}

// A path can only supply a baseline near its label, or a mark touching a
// retained baseline. Use conservative page-space tiles for both passes. If
// bounds are missing or unusually large, decode normally under MAX_COMMANDS.
function searchArea(regions: Segment[], margin: number) {
  const tiles = new Map<number, Set<number>>();
  const bin = (v: number) => Math.floor(v / 32);
  let remaining = 100_000;
  for (const {a, b} of regions) {
    const left = bin(Math.min(a.x, b.x) - margin), right = bin(Math.max(a.x, b.x) + margin);
    const top = bin(Math.min(a.y, b.y) - margin), bottom = bin(Math.max(a.y, b.y) + margin);
    remaining -= (right - left + 1) * (bottom - top + 1);
    if (remaining < 0 || ![left, right, top, bottom].every(Number.isSafeInteger)) return undefined;
    for (let y = top; y <= bottom; y++) {
      const row = tiles.get(y) ?? new Set<number>();
      for (let x = left; x <= right; x++) row.add(x);
      tiles.set(y, row);
    }
  }
  return (m: number[], bounds: ArrayLike<number> | undefined, data: ArrayLike<number>) => {
    let x1, y1, x2, y2;
    if (data.length === 6 && data[0] === 0 && data[3] === 1) {
      x1 = data[1]; y1 = data[2]; x2 = data[4]; y2 = data[5];
    } else if (bounds?.length === 4) {
      x1 = bounds[0]; y1 = bounds[1]; x2 = bounds[2]; y2 = bounds[3];
    } else return true;
    // Transform all four corners, including flipped axes and sheared forms.
    const a = transform(m, x1, y1), b = transform(m, x2, y2);
    const c = transform(m, x1, y2), d = transform(m, x2, y1);
    const left = bin(Math.min(a.x,b.x,c.x,d.x)), right = bin(Math.max(a.x,b.x,c.x,d.x));
    const top = bin(Math.min(a.y,b.y,c.y,d.y)), bottom = bin(Math.max(a.y,b.y,c.y,d.y));
    if ((right-left+1)*(bottom-top+1) > 32 || ![left,right,top,bottom].every(Number.isSafeInteger)) return true;
    for (let y = top; y <= bottom; y++) {
      const row = tiles.get(y);
      if (row) for (let x = left; x <= right; x++) if (row.has(x)) return true;
    }
    return false;
  };
}

type Clip = { left: number; right: number; top: number; bottom: number };
const unlimited: Clip = { left: -Infinity, top: -Infinity, right: Infinity, bottom: Infinity };

function intersectClip(current: Clip, matrix: number[], box: ArrayLike<number>): Clip {
  // A bounding box is not a safe approximation for a rotated/sheared polygon.
  if (!((matrix[0] === 0 && matrix[3] === 0) || (matrix[1] === 0 && matrix[2] === 0))) {
    throw new Error("non-rectangular-clip");
  }
  const a = transform(matrix, box[0], box[1]), b = transform(matrix, box[2], box[3]);
  return {
    left: Math.max(current.left, Math.min(a.x,b.x)), top: Math.max(current.top, Math.min(a.y,b.y)),
    right: Math.min(current.right, Math.max(a.x,b.x)), bottom: Math.min(current.bottom, Math.max(a.y,b.y)),
  };
}

function rectangle(data: ArrayLike<number>) {
  if (!data || (data.length !== 13 && data.length !== 15 && data.length !== 16)
    || data[0] !== 0 || data[3] !== 1 || data[6] !== 1 || data[9] !== 1) return null;
  if (data.length === 13 ? data[12] !== 3 :
      data[12] !== 1 || data[13] !== data[1] || data[14] !== data[2] || (data.length === 16 && data[15] !== 3)) return null;
  const horizontal = data[2] === data[5] && data[4] === data[7] && data[8] === data[11] && data[10] === data[1];
  const vertical = data[1] === data[4] && data[5] === data[8] && data[7] === data[10] && data[11] === data[2];
  return horizontal || vertical ? [data[1], data[2], data[7], data[8]] : null;
}

// PDF clipping implicitly closes each subpath. Keep straight edges in viewport
// coordinates so both concave paths and holes retain their actual visibility.
function polygonEdges(data: ArrayLike<number> | undefined, matrix: number[]): Segment[] {
  if (!data || data.length > 1536) throw new Error("unsupported-clip");
  const edges: Segment[] = [];
  let first: Point | undefined, last: Point | undefined;
  const add = (a: Point, b: Point) => {
    if (a.x !== b.x || a.y !== b.y) edges.push({a, b});
  };
  for (let i = 0; i < data.length;) {
    const op = data[i++];
    if (op === 0 || op === 3) {
      if (first && last) add(last, first);
      last = first;
      if (op === 3) continue;
    } else if (op !== 1 || !last) throw new Error("unsupported-clip");
    const point = transform(matrix, data[i++], data[i++]);
    if (![point.x, point.y].every(Number.isFinite)) throw new Error("unsupported-clip");
    if (op === 0) first = point;
    else if (last) add(last, point);
    last = point;
  }
  if (first && last) add(last, first);
  return edges;
}

function cross(a: Point, b: Point, p: Point) {
  return (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x);
}

function withinPolygon(a: Point, b: Point, edges: Segment[], evenOdd: boolean) {
  let winding = 0;
  for (const {a: start, b: end} of edges) {
    const from = cross(start, end, a), to = cross(start, end, b);
    // Reject any contact with a boundary. Clipping must never create a
    // synthetic endpoint, including where an edge crosses a hole.
    if (Math.min(a.x,b.x) <= Math.max(start.x,end.x) && Math.max(a.x,b.x) >= Math.min(start.x,end.x) &&
        Math.min(a.y,b.y) <= Math.max(start.y,end.y) && Math.max(a.y,b.y) >= Math.min(start.y,end.y) &&
        Math.sign(from) * Math.sign(to) <= 0 &&
        Math.sign(cross(a,b,start)) * Math.sign(cross(a,b,end)) <= 0) return false;
    if (start.y <= a.y && end.y > a.y && from > 0) winding++;
    if (start.y > a.y && end.y <= a.y && from < 0) winding--;
  }
  return evenOdd ? winding % 2 !== 0 : winding !== 0;
}

/** Bounded streaming traversal: no full-page segment array or nested all-lines search. */
async function visit(list: Operators, viewport: number[], signal: AbortSignal | undefined,
  accept: (line: Segment, stroked: boolean, layer?: string) => void, includeFill = false, gridOnly = false, onDot?: (center: Point) => void,
  inArea?: ReturnType<typeof searchArea>, maxCommands = gridOnly ? MAX_CROWDED_COMMANDS : MAX_COMMANDS, includeOutlinedMarks = false) {
  let ctm = [...identity], commands = 0;
  let clip = unlimited, stroke = true, fill = true, pendingClip = 0;
  type Mask = { edges: Segment[]; evenOdd: boolean; parent: Mask | undefined };
  let polygons: Mask | undefined;
  let clipChecks = 0;
  const visible = (a: Point, b: Point) => {
    if (!inside(a) || !inside(b)) return false;
    for (let mask = polygons; mask; mask = mask.parent) {
      clipChecks += Math.max(1, mask.edges.length);
      if (clipChecks > 2_000_000) throw new Error("clip-budget");
      if (!withinPolygon(a, b, mask.edges, mask.evenOdd)) return false;
    }
    return true;
  };
  const groups: (string | undefined)[] = [];
  const stack: { ctm: number[]; clip: Clip; polygons: typeof polygons; stroke: boolean; fill: boolean }[] = [];
  const inside = (p: Point) => p.x >= clip.left && p.x <= clip.right && p.y >= clip.top && p.y <= clip.bottom;
  const paintOps = includeFill ? [20, 21, 22, 23, 24, 25, 26, 27] : [20, 21, 24, 25, 26, 27];
  for (let n = 0; n < list.fnArray.length; n++) {
    if (n % 4096 === 0) { await pause(); signal?.throwIfAborted(); }
    const op = list.fnArray[n], args = list.argsArray[n];
    if (op === 69 || op === 70) groups.push(args?.[0] === "OC" ? ocGroup(args) : groups.at(-1));
    else if (op === 71) groups.pop();
    else if (op === 9 && args?.[0]) {
      for (const [key, value] of args[0]) {
        if (key === "CA") stroke = value > 0;
        if (key === "ca") fill = value > 0;
      }
    } else if (op === 10) stack.push({ctm, clip, polygons, stroke, fill});
    else if (op === 11 || op === 75) {
      const saved = stack.pop();
      if (!saved) throw new Error("invalid-graphics-stack");
      ({ctm, clip, polygons, stroke, fill} = saved);
    }
    else if (op === 12 && args && typeof args.length === "number" && args.length === 6) {
      const matrix = Array.from(args as ArrayLike<number>);
      if (matrix.every((v) => typeof v === "number" && Number.isFinite(v))) ctm = multiply(ctm, matrix);
    } else if (op === 74) {
      stack.push({ctm, clip, polygons, stroke, fill});
      const rawMatrix = args?.[0] as ArrayLike<number> | null | undefined;
      if (rawMatrix && typeof rawMatrix.length === "number" && rawMatrix.length === 6) {
        const matrix = Array.from(rawMatrix);
        if (matrix.every((v) => typeof v === "number" && Number.isFinite(v))) ctm = multiply(ctm, matrix);
      }
      if (args?.[1]?.length === 4) clip = intersectClip(clip, multiply(viewport, ctm), args[1]);
    } else if (op === 29 || op === 30) pendingClip = op;
    else if (op === 91 && pendingClip) {
      // PDF.js emits clip/eoclip followed by the packed path and endPath.
      // Never use the clip boundary itself as a dimension line.
      if (args?.[0] !== 28) throw new Error("unsupported-clip");
      const data = args[1]?.[0];
      const box = rectangle(data);
      const matrix = multiply(viewport, ctm);
      if (box && ((matrix[0] === 0 && matrix[3] === 0) || (matrix[1] === 0 && matrix[2] === 0))) {
        clip = intersectClip(clip, matrix, box);
      } else {
        polygons = { edges: polygonEdges(data, matrix), evenOdd: pendingClip === 30, parent: polygons };
      }
      pendingClip = 0;
    } else if (op === 91 && paintOps.includes(args?.[0])) {
      const stroked = stroke && args[0] !== 22 && args[0] !== 23;
      const filled = fill && args[0] >= 22;
      if (!stroked && !(includeFill && filled)) continue;
      const data = args[1]?.[0];
      if (!data || typeof data.length !== "number") continue;
      // CAD grid lines and slashes are short operator records. Skip compound fills.
      if (gridOnly && data.length > 32) continue;
      let start: Point | null = null, prev: Point | null = null;
      const matrix = multiply(viewport, ctm);
      if (inArea && !inArea(matrix, args[2], data)) continue;
      if (onDot && (filled || (includeOutlinedMarks && stroked))) {
        const dot = circularMark(data, matrix);
        if (dot && visible(dot, dot)) onDot(dot);
      }
      const emit = (a: Point, b: Point) => {
        if (![a.x,a.y,b.x,b.y].every(v => Number.isFinite(v) && Math.abs(v) <= Number.MAX_SAFE_INTEGER)) throw new Error("invalid-coordinate");
        if (Math.hypot(b.x-a.x,b.y-a.y) > 2 && visible(a, b)) accept({ a, b }, stroked, groups.at(-1));
      };
      for (let i = 0; i < data.length;) {
        if (++commands > maxCommands) throw new Error("geometry-budget");
        if (commands % (gridOnly ? 32768 : 4096) === 0) { await pause(); signal?.throwIfAborted(); }
        const command = data[i++];
        if (command === 0 || command === 1) {
          const point = transform(matrix, data[i++], data[i++]);
          if (command === 0) start = point;
          else if (prev) emit(prev, point);
          prev = point;
        } else if (command === 2) { i += 6; prev = null; }
        else if (command === 3) { if (prev && start) emit(prev, start); prev = start; }
        else throw new Error("unsupported-path");
      }
    }
  }
  signal?.throwIfAborted();
}

// A spot height has a small, closed, downward-pointing triangle immediately
// before its number. Only accept all three visible strokes meeting at their
// endpoints. A pair of ticks, an open arrow or nearby prose is insufficient.
function hasLevelTriangle(edges: Segment[], left: number, centerY: number, height: number) {
  const near = (a:Point,b:Point) => Math.hypot(a.x-b.x,a.y-b.y) < 0.1;
  const connected = (a:Point,b:Point) => edges.some(e =>
    (near(e.a,a) && near(e.b,b)) || (near(e.a,b) && near(e.b,a)));
  for (const edge of edges) {
    const [start,end] = edge.a.x < edge.b.x ? [edge.a,edge.b] : [edge.b,edge.a];
    const width = end.x - start.x;
    if (Math.abs(start.y-end.y) > 0.1 || width < height*1.2 || width > height*2 ||
        left < end.x || left-end.x > height*0.45 || Math.abs(start.y-centerY) > height*0.25) continue;
    for (const side of edges) {
      const tip = near(side.a,start) ? side.b : near(side.b,start) ? side.a : null;
      if (tip && Math.abs(tip.x-(start.x+end.x)/2) < 0.1 &&
          Math.abs((tip.y-start.y)/width - 0.29) < 0.03 &&
          Math.abs(tip.y-centerY-height/2) < height*0.2 && connected(tip,end)) return true;
    }
  }
  return false;
}

/** Retain all plausible spans near printed numeric labels, then their local
 * witness/tick geometry. Global text/mixed-scale checks still run separately.
 * The matching budget remains 4000 retained segments, irrespective of page density. */
export async function dimensionGeometry(list: Operators, viewport: number[],
  centers: Point[], signal?: AbortSignal, levelLabels = new Map<Point,{left:number; height:number}>()
): Promise<{ lines: Segment[]; issue: string | null; retainedLimit?: boolean; spotLevels?: Set<Point> }> {
  if (list.fnArray.length > MAX_PAGE_OPERATORS || centers.length > 200) {
    return { lines: [], issue: "This page exceeds the bounded dimension search budget. Use a checked reference in the drawing area." };
  }
  const rows = new Map<number, Point[]>(), columns = new Map<number, Point[]>();
  const levelRows = new Map<number, Point[]>();
  const add = (map: Map<number, Point[]>, key: number, p: Point) => map.set(key, [...(map.get(key) ?? []), p]);
  centers.forEach(p => { add(rows, Math.floor(p.y/32), p); add(columns, Math.floor(p.x/32), p); });
  for (const p of levelLabels.keys()) add(levelRows, Math.floor(p.y/32), p);
  const lines: Segment[] = [], seen = new Set<string>();
  let comparisons = 0, levelEdgeCount = 0;
  const check = () => { if (++comparisons > 2_000_000) throw new Error("comparison-budget"); };
  const retain = (line: Segment) => {
    const endpoints = [`${line.a.x},${line.a.y}`, `${line.b.x},${line.b.y}`].sort();
    const key = endpoints.join(";");
    if (seen.has(key)) return;
    if (lines.length + levelEdgeCount >= MAX_RETAINED) throw new Error("relevant-budget");
    seen.add(key); lines.push(line);
  };
  const levelEdges = new Map<Point,Segment[]>();
  try {
    await visit(list, viewport, signal, line => {
      const dx = Math.abs(line.b.x-line.a.x), dy = Math.abs(line.b.y-line.a.y);
      if (levelLabels.size && dx >= 2 && dx <= 20 && dy <= 7) {
        for (let bucket = Math.floor((line.a.y-8)/32); bucket <= Math.floor((line.a.y+8)/32); bucket++) {
          for (const point of levelRows.get(bucket) ?? []) {
            check();
            const label = levelLabels.get(point);
            if (!label || ![line.a,line.b].every(p => p.x <= label.left && p.x >= label.left-2.5*label.height &&
                Math.abs(p.y-point.y) <= label.height*0.75)) continue;
            const edges = levelEdges.get(point) ?? [];
            // An overfull neighbourhood is inconclusive. Retain one
            // overflow sentinel so a partial triangle can never qualify.
            if (edges.length <= 12) {
              if (lines.length + levelEdgeCount >= MAX_RETAINED) throw new Error("relevant-budget");
              edges.push(line);
              levelEdgeCount++;
            }
            levelEdges.set(point, edges);
          }
        }
      }
      const horizontal = dy < 1 && dx > 2, vertical = dx < 1 && dy > 2;
      if (!horizontal && !vertical) return;
      const across = horizontal ? line.a.y : line.a.x;
      const lo = horizontal ? Math.min(line.a.x,line.b.x) : Math.min(line.a.y,line.b.y);
      const hi = horizontal ? Math.max(line.a.x,line.b.x) : Math.max(line.a.y,line.b.y);
      const buckets = horizontal ? rows : columns;
      for (let bucket = Math.floor((across-24)/32); bucket <= Math.floor((across+24)/32); bucket++) {
        if ((buckets.get(bucket) ?? []).some(p => {
          check();
          const along = horizontal ? p.x : p.y, offset = Math.abs((horizontal ? p.y : p.x)-across);
          if (hi - lo < 30) return offset < 12 && Math.abs(along - (hi + lo) / 2) <= 2;
          return offset <= 24 && along >= lo+(hi-lo)*0.15 && along <= hi-(hi-lo)*0.15;
        })) { retain(line); return; }
      }
    }, false, false, undefined, searchArea(centers.map(p => ({a:p, b:p})), 25));
    if (!lines.length) return { lines, issue: null };
    const spans = lines.slice();
    // A continuous dimension line can contain several printed lengths. Index
    // the rows so only perpendicular lines crossing that exact row can divide it.
    // Swap the axes for vertical dimensions and rotated PDF pages.
    const baselines = [new Map<number, Segment[]>(), new Map<number, Segment[]>()];
    const dividers = new Map<Segment, Set<number>>();
    for (const span of spans) {
      const horizontal = Math.abs(span.a.y - span.b.y) < 1;
      const index = baselines[horizontal ? 0 : 1];
      const row = Math.floor((horizontal ? span.a.y : span.a.x) / 16);
      const group = index.get(row) ?? [];
      group.push(span);
      index.set(row, group);
    }
    function recordDivider(line: Segment, vertical: boolean) {
      const x = vertical ? line.a.x : line.a.y;
      const start = vertical ? line.a.y : line.a.x;
      const end = vertical ? line.b.y : line.b.x;
      const lo = Math.min(start, end) + 0.8, hi = Math.max(start, end) - 0.8;
      const index = baselines[vertical ? 0 : 1];
      for (const [bin, group] of index) {
        check();
        if (bin < Math.floor(lo / 16) || bin > Math.floor(hi / 16)) continue;
        for (const span of group) {
          check();
          const row = vertical ? span.a.y : span.a.x;
          if (row < lo || row > hi) continue;
          const a = vertical ? span.a.x : span.a.y, b = vertical ? span.b.x : span.b.y;
          if (x < Math.min(a,b) - 0.5 || x > Math.max(a,b) + 0.5) continue;
          const cuts = dividers.get(span) ?? new Set<number>();
          cuts.add(x);
          if (cuts.size > 500) throw new Error("divider-budget");
          dividers.set(span, cuts);
        }
      }
    }
    const endpoints = new Map<string, Point[]>();
    lines.forEach(line => [line.a,line.b].forEach(p => {
      const key = `${Math.floor(p.x/16)},${Math.floor(p.y/16)}`;
      const group = endpoints.get(key) ?? [];
      group.push(p);
      endpoints.set(key, group);
    }));
    // Only keep marks touching a retained span. A dot and a slash cannot
    // corroborate each other. The same mark may terminate adjacent spans.
    const dots = new Set<Point>(), ticks = new Set<Point>();
    function mark(center: Point, targets: Set<Point>) {
      for (let x = Math.floor((center.x - 1) / 16); x <= Math.floor((center.x + 1) / 16); x++) {
        for (let y = Math.floor((center.y - 1) / 16); y <= Math.floor((center.y + 1) / 16); y++) {
          for (const p of endpoints.get(`${x},${y}`) ?? []) {
            check();
            if (Math.hypot(p.x - center.x, p.y - center.y) <= 0.65) targets.add(p);
          }
        }
      }
    }
    await visit(list, viewport, signal, (line, stroked) => {
      const dx = Math.abs(line.b.x - line.a.x), dy = Math.abs(line.b.y - line.a.y);
      if (stroked && dx < 0.25) recordDivider(line, true);
      if (stroked && dy < 0.25) recordDivider(line, false);
      if (dx >= 2 && dx <= 9 && dy >= 2 && dy <= 9 && Math.abs(dx - dy) < 1) {
        mark({ x: (line.a.x + line.b.x) / 2, y: (line.a.y + line.b.y) / 2 }, ticks);
      }
      if (Math.hypot(line.b.x-line.a.x,line.b.y-line.a.y) > 100) return;
      const minX = Math.min(line.a.x,line.b.x)-3, maxX = Math.max(line.a.x,line.b.x)+3;
      const minY = Math.min(line.a.y,line.b.y)-3, maxY = Math.max(line.a.y,line.b.y)+3;
      for (let x = Math.floor(minX/16); x <= Math.floor(maxX/16); x++) {
        for (let y = Math.floor(minY/16); y <= Math.floor(maxY/16); y++) {
          if ((endpoints.get(`${x},${y}`) ?? []).some(p => {
            check();
            return p.x >= minX && p.x <= maxX && p.y >= minY && p.y <= maxY;
          })) { retain(line); return; }
        }
      }
    }, true, false, center => mark(center, dots), searchArea(spans, 4));
    for (const span of spans) {
      const cuts = dividers.get(span);
      if (cuts && cuts.size >= 2) {
        const horizontal = Math.abs(span.a.y - span.b.y) < 1;
        const point = (x: number) => horizontal ? { x, y: span.a.y } : { x: span.a.x, y: x };
        const ordered = Array.from(cuts).sort((a, b) => a - b);
        if (ordered.length === 2 && Math.abs(ordered[1] - ordered[0] - Math.hypot(span.b.x - span.a.x, span.b.y - span.a.y)) < 1) {
          span.pairedMarks = true;
          if (ordered[1] - ordered[0] < 30) span.inferredDividers = true;
        } else if (ordered.length > 2) {
          for (let i = 1; i < ordered.length; i++) {
            const left = ordered[i - 1], right = ordered[i];
            if (right - left > 2) retain({ a: point(left), b: point(right), pairedMarks: true, inferredDividers: true });
          }
        }
      }
      if ((dots.has(span.a) && dots.has(span.b)) || (ticks.has(span.a) && ticks.has(span.b))) {
        span.pairedMarks = true;
        span.inferredDividers = false;
        span.matchedEndSymbols = true;
      }
    }
    const spotLevels = new Set<Point>();
    for (const [point,edges] of levelEdges) {
      const label = levelLabels.get(point);
      if (label && edges.length <= 12 && hasLevelTriangle(edges, label.left, point.y, label.height)) spotLevels.add(point);
    }
    return { lines, issue: null, spotLevels };
  } catch (error) {
    if (signal?.aborted) throw error;
    return { lines: [], retainedLimit: error instanceof Error && error.message === "relevant-budget", issue: "The relevant dimension geometry exceeds the safe processing budget or uses unsupported paths. No scale was chosen. Use a checked reference in the drawing area." };
  }
}

export function isoPaperIndex(width: number, height: number) {
  return [[1189,841],[841,594],[594,420],[420,297],[297,210]].findIndex(([long,short]) =>
    Math.abs(Math.max(width,height)*25.4/72-long)<1 && Math.abs(Math.min(width,height)*25.4/72-short)<1);
}

// A dimension chain on consecutive lettered axes can be checked independently
// of the dense floor hatching. Never infer a distance from paper size alone.
export async function gridDimensions(list: Operators, viewport: number[], width: number, height: number,
  labels: { text: string; center: Point }[], signal?: AbortSignal) {
  if (list.fnArray.length > MAX_PAGE_OPERATORS || !Number.isFinite(width+height)) return [];
  const paper = isoPaperIndex(width, height);
  if (paper<0) return [];
  const ratios = new Set<string>();
  let scale = 0;
  for (const {text} of labels) {
    if (/\b(?:detail|inset|NTS)\b|not\s+to\s+scale/i.test(text)) return [];
    for (const m of text.matchAll(/\b1\s*:\s*(\d+(?:\.\d+)?)\b/g)) ratios.add(m[1]);
    const note = text.trim().match(/^1\s*:\s*(\d+)\s+at\s+A([0-4])$/i);
    if (note) {
      if (Number(note[2])!==paper) return [];
      scale = Number(note[1]);
    }
  }
  if (!scale || ratios.size!==1) return [];
  const top = labels.filter(l => l.center.y > 0 && l.center.y < height*.15);
  const axes = top.filter(l => /^[A-Z]$/.test(l.text.trim())).sort((a,b)=>a.center.x-b.center.x);
  if (axes.length<3 || axes.length>26 || top.length>300) return [];
  const spans = new Map<string,Segment>(), ticks: Point[] = [];
  try {
    await visit(list,viewport,signal,line=>{
      const {a,b}=line;
      if (Math.min(a.y,b.y)<0 || Math.max(a.y,b.y)>height*.15) return;
      const dx=Math.abs(a.x-b.x), dy=Math.abs(a.y-b.y);
      if (dx>=30 && dy<.25) {
        const span=a.x<b.x?line:{a:b,b:a};
        spans.set([span.a.x,span.b.x,span.a.y].join(':'),span);
      } else if (dx>=2 && dx<=9 && dy>=2 && dy<=9 && Math.abs(dx-dy)<1) {
        ticks.push({x:(a.x+b.x)/2,y:(a.y+b.y)/2});
      }
      if (spans.size>500 || ticks.length>1500) throw Error('grid budget');
    },true,true);
  } catch { signal?.throwIfAborted(); return []; }
  const marked = (p:Point)=>ticks.some(t=>Math.hypot(t.x-p.x,t.y-p.y)<.65);
  const chain: {a:Point;b:Point;mm:number;label:typeof labels[number]}[] = [];
  for (let i=1;i<axes.length;i++) {
    const left=axes[i-1],right=axes[i];
    if (right.text.trim().charCodeAt(0)!==left.text.trim().charCodeAt(0)+1 ||
        Math.abs(left.center.y-right.center.y)>1) continue;
    const lines=[...spans.values()].filter(({a,b})=>Math.abs(a.x-left.center.x)<1.5 &&
      Math.abs(b.x-right.center.x)<1.5 && a.y-left.center.y>8 && a.y-left.center.y<45 &&
      marked(a) && marked(b));
    if (!lines.length) return [];
    if (lines.length!==1) return [];
    const {a,b}=lines[0];
    const values=top.filter(l=>Math.abs(l.center.x-(a.x+b.x)/2)<2 &&
      a.y-l.center.y>1 && a.y-l.center.y<12 && /\d/.test(l.text));
    if (values.length!==1 || !/^[1-9]\d{2,5}$/.test(values[0].text.trim())) return [];
    const mm=Number(values[0].text);
    if (Math.abs(mm/((b.x-a.x)*25.4/72*scale)-1)>.001) return [];
    if (chain.length && Math.hypot(chain[chain.length-1].b.x-a.x,chain[chain.length-1].b.y-a.y)>.5) return [];
    chain.push({a,b,mm,label:values[0]});
  }
  const scales=chain.map(s=>s.mm/(s.b.x-s.a.x));
  return chain.length>=2 && Math.max(...scales)/Math.min(...scales)<=1.001 ? chain : [];
}

function ocGroup(args: unknown[]): string | undefined {
  const group = args?.[1] as { type?: string; id?: string } | undefined;
  return group?.type === "OCG" && typeof group.id === "string" ? group.id : undefined;
}

// Preserve every possible layer for repeated labels. Unlayered or split
// text must continue through the ordinary geometry checks.
function numericTextLayers(list: Operators) {
  const groups: (string | undefined)[] = [];
  const layers = new Map<string, Set<string | undefined>>();
  for (let i = 0; i < list.fnArray.length; i++) {
    const op = list.fnArray[i], args = list.argsArray[i];
    if (op === 69 || op === 70) groups.push(args?.[0] === "OC" ? ocGroup(args) : groups.at(-1));
    else if (op === 71) groups.pop();
    else if (op === 44 && Array.isArray(args?.[0])) {
      const value = args[0].map((glyph: {unicode?:string} | number) =>
        typeof glyph === "object" ? glyph?.unicode : "").join("").trim();
      if (!/^\d+(?:\s*mm)?$/i.test(value)) continue;
      const group = layers.get(value) ?? new Set();
      group.add(groups.at(-1));
      layers.set(value, group);
    }
  }
  return layers;
}

// Last resort on sheets with an independently verified horizontal grid.
// Stream only strips around repeated label rows. The grid checks the result,
// never supplies an endpoint. No partial result escapes a budget failure.
export async function crowdedDimensionRows(list: Operators, viewport: number[],
  labels: {text:string; center:Point; depthNote?:boolean}[], signal?: AbortSignal) {
  if (list.fnArray.length > MAX_PAGE_OPERATORS || labels.length > 260) return [];
  type Stroke = {
    level:number; start:number; end:number; left:number; right:number;
    vertical:boolean; layer?: string; label: typeof labels[number];
  };
  type Span = { a:Point; b:Point; text:string; vertical:boolean; marked:boolean; atStrokeEnds:boolean; directWitnesses:boolean };
  // A standalone decimal without a unit (e.g. a spot elevation) cannot
  // establish millimetres. Keep such labels in runs to prevent bridging them.
  const targets = labels.filter(l => /^[1-9]\d{2,5}$|[a-z]/i.test(l.text.trim()) ||
    labels.some(other => other !== l && Math.abs(l.center.y-other.center.y) < 0.8));
  if (!targets.length) return [];
  let remaining = 2_000_000;
  const check = () => { if (--remaining < 0) throw new Error("row-budget"); };
  const bin = (v:number) => Math.floor(v/16);
  const strokes: Stroke[] = [];
  const seenStrokes = new Map<typeof targets[number], Set<string>>();
  const index = [new Map<number, Stroke[]>(),new Map<number, Stroke[]>()];
  const labelsByLevel = [new Map<number, typeof targets>(), new Map<number, typeof targets>()];
  for (const label of targets) {
    for (const [axis, coordinate] of [label.center.y, label.center.x].entries()) {
      const bins = labelsByLevel[axis];
      const key = bin(coordinate);
      const group = bins.get(key) ?? [];
      group.push(label);
      bins.set(key, group);
    }
  }
  const area = searchArea(targets.map(({center})=>({a:center,b:center})),13);
  try {
    const textLayers = numericTextLayers(list);
    await visit(list,viewport,signal,({a,b}, _stroked, layer) => {
      const vertical = Math.abs(a.x-b.x) < 0.1;
      if (!vertical && Math.abs(a.y-b.y) >= 0.1) return;
      const level = vertical ? a.x : a.y;
      const start = vertical ? Math.min(a.y,b.y) : Math.min(a.x,b.x);
      const end = vertical ? Math.max(a.y,b.y) : Math.max(a.x,b.x);
      const axis = vertical ? 1 : 0;
      const firstKey = bin(level - 12);
      const lastKey = bin(level + 12);
      if (!Number.isSafeInteger(firstKey) || !Number.isSafeInteger(lastKey)) return;
      for (let key = firstKey; key <= lastKey; key++) {
        for (const label of labelsByLevel[axis].get(key) ?? []) {
          check();
          const {x,y} = label.center;
          const along = vertical ? y : x;
          if (Math.abs(level-(vertical ? x : y)) >= 12 || along <= start || along >= end) continue;
          const keys = seenStrokes.get(label) ?? new Set<string>();
          const keyValue = [vertical, level, start, end, layer].join(",");
          if (keys.has(keyValue)) continue;
          keys.add(keyValue);
          seenStrokes.set(label, keys);
          if (strokes.length >= MAX_RETAINED) throw new Error("row-budget");
          const stroke = {level,start,end,left:-Infinity,right:Infinity,vertical,layer,label};
          strokes.push(stroke);
          const bins = index[axis];
          const group = bins.get(bin(level)) ?? [];
          group.push(stroke);
          bins.set(bin(level),group);
        }
      }
    }, false, false, undefined, area, MAX_CROWDED_COMMANDS);

    // Stream perpendicular marks, retaining only the first one on either
    // side of the label. Never jump a nearer crossing to fit the grid.
    const regions = strokes.map(({level,start,end,vertical}) => vertical
      ? {a:{x:level,y:start},b:{x:level,y:end}}
      : {a:{x:start,y:level},b:{x:end,y:level}});
    const marks = new Map<string, Point[]>();
    const seenMarks = new Set<string>();
    function recordMark(p: Point) {
      const coordinate = `${p.x},${p.y}`;
      if (seenMarks.has(coordinate)) return;
      if (seenMarks.size >= MAX_RETAINED) throw new Error("row-budget");
      seenMarks.add(coordinate);
      const key = `${bin(p.x)},${bin(p.y)}`;
      const points = marks.get(key) ?? [];
      points.push(p);
      marks.set(key, points);
    }
    await visit(list,viewport,signal,({a,b}) => {
      const dx = Math.abs(a.x - b.x), dy = Math.abs(a.y - b.y);
      if (dx >= 2 && dx <= 9 && dy >= 2 && dy <= 9 && Math.abs(dx - dy) < 1) {
        recordMark({ x: (a.x + b.x) / 2, y: (a.y + b.y) / 2 });
      }
      const vertical = Math.abs(a.y-b.y) < 0.1;
      if (!vertical && Math.abs(a.x-b.x) >= 0.1) return;
      const at = vertical ? a.y : a.x;
      const lo = (vertical ? Math.min(a.x,b.x) : Math.min(a.y,b.y))+0.8;
      const hi = (vertical ? Math.max(a.x,b.x) : Math.max(a.y,b.y))-0.8;
      const bins = index[vertical ? 1 : 0];
      const update = (group:Stroke[]) => {
        for (const s of group) {
          check();
          // A dot can mask up to its radius (3 pt) of the printed stroke.
          if (s.level < lo || s.level > hi || at < s.start-3 || at > s.end+3) continue;
          const along = vertical ? s.label.center.y : s.label.center.x;
          if (at <= along) s.left = Math.max(s.left,at);
          if (at >= along) s.right = Math.min(s.right,at);
        }
      };
      if (bin(hi)-bin(lo) <= 2) {
        for (let n=bin(lo); n<=bin(hi); n++) update(bins.get(n) ?? []);
      } else {
        for (const [n,group] of bins) {
          check();
          if (n >= bin(lo) && n <= bin(hi)) update(group);
        }
      }
    }, true, false, recordMark, searchArea(regions, 4), MAX_CROWDED_COMMANDS, true);

    function hasMark(p: Point) {
      for (let x = bin(p.x - 0.25); x <= bin(p.x + 0.25); x++) {
        for (let y = bin(p.y - 0.25); y <= bin(p.y + 0.25); y++) {
          for (const mark of marks.get(`${x},${y}`) ?? []) {
            check();
            if (Math.hypot(p.x - mark.x, p.y - mark.y) < 0.25) return true;
          }
        }
      }
      return false;
    }

    const matches = new Map<typeof labels[number],Map<string,Span>>();
    for (const {vertical,level,left,right,label,start,end,layer} of strokes) {
      const along = vertical ? label.center.y : label.center.x;
      if (!Number.isFinite(left+right) || right-left <= 2 ||
          Math.abs((left+right)/2-along) > Math.min(2,(right-left)/4)) continue;
      const point = (v:number) => vertical ? {x:level,y:v} : {x:v,y:level};
      const options = matches.get(label) ?? new Map<string,Span>();
      const a = point(left), b = point(right);
      // A nearby wall or a line cut by two unrelated crossings cannot
      // compete with a dimension whose stroke terminates at both symbols.
      const atStrokeEnds = Math.abs(left - start) <= 3 && Math.abs(right - end) <= 3;
      const marked = atStrokeEnds && hasMark(a) && hasMark(b);
      // Keep symbol-marked alternatives even when their text and strokes
      // were exported to different groups. A bare foreign stroke alone
      // cannot identify the endpoints of a layered CAD annotation.
      const layers = textLayers.get(label.text.trim());
      if (!marked && layer && layers && !layers.has(undefined) && !layers.has(layer)) continue;
      // Bare witnesses must actually meet the stroke. Only an endpoint
      // symbol can explain a wider gap in a dimension line.
      const directWitnesses = Math.abs(left - start) <= 0.25 && Math.abs(right - end) <= 0.25;
      const key = [vertical, level, left, right].join(",");
      const previous = options.get(key);
      options.set(key, {
        a, b, text: label.text, vertical,
        marked: marked || !!previous?.marked,
        atStrokeEnds: atStrokeEnds || !!previous?.atStrokeEnds,
        directWitnesses: directWitnesses || !!previous?.directWitnesses,
      });
      matches.set(label,options);
    }
    // Prefer actual symbols for proposals. Check every other independently
    // witnessed alternative for conflict, even if the preferred span is
    // unique. Singletons are never eligible to become a proposed chain.
    const conflictOnly: Span[][] = [];
    // Check isolated witnesses for conflict too. Only contiguous runs on
    // one horizontal label row can be offered alongside the verified grid.
    const chains: Span[][] = [];
    const ordered = [...labels].sort((a,b) => a.center.y-b.center.y);
    while (ordered.length) {
      const row = ordered.filter(l => l.center.y - ordered[0].center.y < 0.8);
      if (!row.length) throw new Error("invalid-label");
      ordered.splice(0,row.length);
      let chain: Span[] = [];
      let incomplete = false;
      for (const label of row.sort((a,b)=>a.center.x-b.center.x)) {
        const options = matches.get(label);
        const all = options ? [...options.values()] : [];
        const marked = all.filter(span => span.marked);
        // A shaft depth note cannot measure a nearby wall's width. Check
        // every competing witness if symbols tie the number to a dimension.
        if (label.depthNote && !marked.length && all.every(span => !span.vertical)
            && all.filter(span => span.directWitnesses).length <= 1) continue;
        const preferred = marked.length ? marked : all;
        const span = preferred.length === 1 ? preferred[0] : undefined;
        for (const option of all) {
          if (option === span) continue;
          if (option.marked || option.directWitnesses ||
              (option.atStrokeEnds && /[a-z]$/i.test(option.text.trim()))) conflictOnly.push([option]);
        }
        if (!span || span.vertical) {
          if (span) chains.push([span]);
          incomplete = true;
          continue;
        }
        const previous = chain.at(-1);
        if (previous && (Math.abs(previous.b.x-span.a.x)>0.05 || Math.abs(previous.b.y-span.a.y)>0.05)) {
          chains.push(chain);
          chain = [];
        }
        chain.push(span);
      }
      if (incomplete) chains.push(...chain.map(s=>[s]));
      else if (chain.length) chains.push(chain);
    }
    return [...chains, ...conflictOnly];
  } catch (error) {
    if (signal?.aborted) throw error;
    return [];
  }
}
