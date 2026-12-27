import { test } from "node:test";
import assert from "node:assert/strict";
import { crowdedDimensionRows, dimensionGeometry } from "./dimension-geometry";
import { matchDimensions } from "./auto-calibration";
import type { PDFPageProxy } from "pdfjs-dist";

const operators = (data: number[]) => ({ fnArray: [91], argsArray: [[20,[data]]] }) as unknown as Awaited<ReturnType<PDFPageProxy["getOperatorList"]>>;
const identity = [1,0,0,1,0,0];

test("packed path command budget fails closed even with a single operator", async () => {
  const data = Array.from({length:100_001},()=>[0,1,1]).flat();
  const result = await dimensionGeometry(operators(data),identity,[{x:50,y:50}]);
  assert.equal(result.lines.length,0);
  assert.match(result.issue??"",/safe processing budget/);
});

test("short endpoint witnesses are retained even far from the printed label", async () => {
  const data = [0,10,100,1,510,100, 0,10,90,1,10,110, 0,510,90,1,510,110];
  const result = await dimensionGeometry(operators(data),identity,[{x:250,y:110}]);
  assert.equal(result.issue,null);
  assert.equal(result.lines.length,3);
});

test("aborted geometry does not return partial evidence", async () => {
  const controller = new AbortController(); controller.abort();
  await assert.rejects(dimensionGeometry(operators([0,0,0,1,100,0]),identity,[{x:50,y:10}],controller.signal),
    {name:"AbortError"});
});

test("a running packed-path traversal yields to cancellation before completing", async () => {
  const controller = new AbortController();
  const data = Array.from({length:40_000},()=>[0,1,1,1,8,6]).flat();
  const promise = dimensionGeometry(operators(data),identity,[{x:50,y:50}],controller.signal);
  setTimeout(()=>controller.abort(),1);
  await assert.rejects(promise,{name:"AbortError"});
});

test("too many locally plausible spans cannot return a partial scale", async () => {
  const data = Array.from({length:4001},(_,i)=>[0,0,100+i/1000,1,500,100+i/1000]).flat();
  const result = await dimensionGeometry(operators(data),identity,[{x:250,y:110}]);
  assert.equal(result.lines.length,0);
  assert.match(result.issue??"",/safe processing budget/);
});

test("endpoint matching has its own finite comparison budget", () => {
  const lines = Array.from({length:2500},(_,i)=>({a:{x:0,y:100+i/10000},b:{x:500,y:100+i/10000}}));
  const labels = Array.from({length:200},()=>({text:"6000 mm",center:{x:250,y:110}}));
  const result = matchDimensions(labels,lines,600,600);
  assert.equal(result.candidates.length,0);
  assert.match(result.issue??"",/bounded comparison budget/);
});

test("Form XObject transforms and filled endpoint arrowheads are preserved for dimension matching", async () => {
  const list = {
    fnArray: [74, 91, 91, 91, 75],
    argsArray: [
      [new Float32Array([1, 0, 0, 1, 100, 50]), null],
      [20, [[0, 0, 50, 1, 200, 50]]],
      [22, [[0, 0, 50, 1, 8, 46, 1, 8, 54, 3]]],
      [22, [[0, 200, 50, 1, 192, 46, 1, 192, 54, 3]]],
      [],
    ],
  } as unknown as Awaited<ReturnType<PDFPageProxy["getOperatorList"]>>;
  const result = await dimensionGeometry(list, identity, [{ x: 200, y: 110 }]);
  assert.equal(result.issue, null);
  const matched = matchDimensions([{ text: "2000 mm", center: { x: 200, y: 110 } }], result.lines, 600, 600);
  assert.equal(matched.issue, null);
  assert.equal(matched.candidates.length, 1);
  assert.deepEqual(matched.candidates[0]?.points, [
    { x: 100 / 600, y: 100 / 600 },
    { x: 300 / 600, y: 100 / 600 },
  ]);
});

const dimLines = [
  { a: { x: 100, y: 400 }, b: { x: 400, y: 400 } },
  { a: { x: 100, y: 385 }, b: { x: 100, y: 415 } },
  { a: { x: 400, y: 385 }, b: { x: 400, y: 415 } },
];

test("detail inset text far from dimension spans does not reject valid calibration", () => {
  const labels = [
    { text: "6000 mm", center: { x: 250, y: 410 } },
    { text: "INSET - DETAIL A", center: { x: 50, y: 550 } },
  ];
  const result = matchDimensions(labels, dimLines, 600, 600);
  assert.equal(result.issue, null);
  assert.equal(result.candidates.length, 1);
  assert.equal(result.candidates[0].knownDistanceMm, 6000);
});

test("detail text near dimension spans rejects page-wide calibration", () => {
  const labels = [
    { text: "6000 mm", center: { x: 250, y: 410 } },
    { text: "DETAIL", center: { x: 250, y: 415 } },
  ];
  const result = matchDimensions(labels, dimLines, 600, 600);
  assert.equal(result.candidates.length, 0);
  assert.match(result.issue ?? "", /detail, inset/);
});

test("inset text near dimension spans rejects page-wide calibration", () => {
  const labels = [
    { text: "6000 mm", center: { x: 250, y: 410 } },
    { text: "INSET - SEE SHEET A-201", center: { x: 250, y: 415 } },
  ];
  const result = matchDimensions(labels, dimLines, 600, 600);
  assert.equal(result.candidates.length, 0);
  assert.match(result.issue ?? "", /detail, inset/);
});

test("not to scale text is a blanket refusal regardless of position", () => {
  const labels = [
    { text: "6000 mm", center: { x: 250, y: 410 } },
    { text: "NOT TO SCALE", center: { x: 50, y: 550 } },
  ];
  const result = matchDimensions(labels, dimLines, 600, 600);
  assert.equal(result.candidates.length, 0);
  assert.match(result.issue ?? "", /detail, inset/);
});

test("cross-reference style detail text does not reject when not near geometry", () => {
  const labels = [
    { text: "6000 mm", center: { x: 250, y: 410 } },
    { text: "See A02 for enlarged repeated detail.", center: { x: 50, y: 550 } },
  ];
  const result = matchDimensions(labels, dimLines, 600, 600);
  assert.equal(result.issue, null);
  assert.equal(result.candidates.length, 1);
  assert.equal(result.candidates[0].knownDistanceMm, 6000);
});

const dimLinesWithAmbiguous = [
  // Span 1: 1500 mm explicit reference, horizontal y=400, x=100 to 400
  { a: { x: 100, y: 400 }, b: { x: 400, y: 400 } },
  { a: { x: 100, y: 385 }, b: { x: 100, y: 415 } },
  { a: { x: 400, y: 385 }, b: { x: 400, y: 415 } },
  // Span 2: ambiguous "1,500 m", horizontal y=300, x=50 to 350
  { a: { x: 50, y: 300 }, b: { x: 350, y: 300 } },
  { a: { x: 50, y: 285 }, b: { x: 50, y: 315 } },
  { a: { x: 350, y: 285 }, b: { x: 350, y: 315 } },
];

test("ambiguous comma-grouped metre resolves only against an independent explicit-unit reference", () => {
  const labels = [
    { text: "1500 mm", center: { x: 250, y: 410 } },
    { text: "1,500 m", center: { x: 200, y: 305 } },
  ];
  const result = matchDimensions(labels, dimLinesWithAmbiguous, 600, 600);
  assert.equal(result.issue, null);
  assert.equal(result.candidates.length, 2);
  assert.deepEqual(result.candidates.map((c: any) => c.knownDistanceMm).sort(), [1500, 1500]);
});

test("ambiguous comma-grouped metre rejected when no independent reference exists", () => {
  const labels = [
    { text: "1,500 m", center: { x: 200, y: 305 } },
  ];
  const result = matchDimensions(labels, dimLinesWithAmbiguous.slice(3), 600, 600);
  assert.equal(result.candidates.length, 0);
  assert.match(result.issue ?? "", /ambiguous.*formatting/);
});

test("ambiguous comma number rejected when independent reference conflicts", () => {
  // Span 1: "3000 mm" on 300px line → scale 10 mm/px
  // Span 2: "1,500 m" on 300px line → 1500/300=5 or 1,500,000/300=5000, neither matches 10
  const conflictingLines = [
    { a: { x: 100, y: 400 }, b: { x: 400, y: 400 } },
    { a: { x: 100, y: 385 }, b: { x: 100, y: 415 } },
    { a: { x: 400, y: 385 }, b: { x: 400, y: 415 } },
    { a: { x: 50, y: 300 }, b: { x: 350, y: 300 } },
    { a: { x: 50, y: 285 }, b: { x: 50, y: 315 } },
    { a: { x: 350, y: 285 }, b: { x: 350, y: 315 } },
  ];
  const labels = [
    { text: "3000 mm", center: { x: 250, y: 410 } },
    { text: "1,500 m", center: { x: 200, y: 305 } },
  ];
  const result = matchDimensions(labels, conflictingLines, 600, 600);
  assert.equal(result.candidates.length, 0);
  assert.match(result.issue ?? "", /ambiguous.*formatting/);
});


const makeSpan = (x1: number, x2: number, y: number) => [
  { a: { x: x1, y }, b: { x: x2, y } },
  { a: { x: x1, y: y - 12 }, b: { x: x1, y: y + 12 } },
  { a: { x: x2, y: y - 12 }, b: { x: x2, y: y + 12 } },
];
const labelAt = (text: string, x: number, y: number) => ({ text, center: { x, y } });

test("same-span explicit millimetre labels cannot corroborate an ambiguous metre dimension", () => {
  const lines = makeSpan(50, 350, 400);
  const result = matchDimensions([labelAt("1,500 m", 145, 410), labelAt("1500 mm", 270, 410)], lines, 600, 600);
  assert.equal(result.candidates.length, 0);
  assert.match(result.issue ?? "", /ambiguous.*formatting/);
});

test("same-span grouped-metre labels cannot corroborate an ambiguous metre dimension", () => {
  const lines = makeSpan(50, 350, 400);
  const result = matchDimensions([labelAt("1,500 m", 145, 410), labelAt("1500000 mm", 270, 410)], lines, 600, 600);
  assert.equal(result.candidates.length, 0);
  assert.match(result.issue ?? "", /ambiguous.*formatting/);
});

test("distinct equal-length millimetre span independently resolves decimal-comma metres", () => {
  const lines = [...makeSpan(50, 350, 400), ...makeSpan(50, 350, 250)];
  const result = matchDimensions([labelAt("1,500 m", 145, 410), labelAt("1500 mm", 145, 260)], lines, 600, 600);
  assert.equal(result.issue, null);
  assert.deepEqual(result.candidates.map(c => c.knownDistanceMm), [1500, 1500]);
});

test("distinct equal-length millimetre span independently resolves grouped metres", () => {
  const lines = [...makeSpan(50, 350, 400), ...makeSpan(50, 350, 250)];
  const result = matchDimensions([labelAt("1,500 m", 145, 410), labelAt("1500000 mm", 145, 260)], lines, 600, 600);
  assert.equal(result.issue, null);
  assert.deepEqual(result.candidates.map(c => c.knownDistanceMm), [1_500_000, 1_500_000]);
});

for (const [label, reference, span, referenceSpan, expected] of [
  ["9,999 m", "4999500 mm", 450, 225, 9_999_000],
  ["10,000 m", "5000000 mm", 450, 225, 10_000_000],
] as const) test(`${label} may resolve at or below the inclusive safe range`, () => {
  const lines = [...makeSpan(50, 50 + span, 400), ...makeSpan(50, 50 + referenceSpan, 250)];
  const result = matchDimensions([labelAt(label, 50 + span * 0.4, 410), labelAt(reference, 50 + referenceSpan * 0.4, 260)], lines, 600, 600);
  assert.equal(result.issue, null);
  assert.ok(result.candidates.some(c => c.knownDistanceMm === expected));
});

test("resolved comma-grouped metre value above the safe range refuses the page", () => {
  const lines = [...makeSpan(50, 500, 400), ...makeSpan(50, 350, 250)];
  const result = matchDimensions([labelAt("13,500 m", 230, 410), labelAt("9000000 mm", 170, 260)], lines, 600, 600);
  assert.equal(result.candidates.length, 0);
  assert.match(result.issue ?? "", /ambiguous.*formatting/);
});

test("resolved reading above the safe range is rejected while retaining the valid maximum", () => {
  const lines = [...makeSpan(50, 500, 400), ...makeSpan(50, 275, 250)];
  const result = matchDimensions([labelAt("10,001 m", 230, 410), labelAt("5000500 mm", 140, 260)], lines, 600, 600);
  assert.equal(result.candidates.length, 0);
  assert.match(result.issue ?? "", /ambiguous.*formatting/);
});

test("oversized directly parsed metre dimension cannot be skipped in favor of another reference", () => {
  const lines = [...makeSpan(50, 350, 400), ...makeSpan(50, 350, 250)];
  const result = matchDimensions([labelAt("1500000 m", 145, 410), labelAt("3000 mm", 145, 260)], lines, 600, 600);
  assert.equal(result.candidates.length, 0);
  assert.match(result.issue ?? "", /safe calibration range/);
});

test("interior crossings cannot replace a witnessed full span with a shorter scale", async () => {
  const data = [90, 210].flatMap(y => [
    0,20,y,1,220,y,
    0,20,y-7,1,20,y+7, 0,220,y-7,1,220,y+7,
    0,80,y-7,1,80,y+7, 0,160,y-7,1,160,y+7,
  ]);
  const labels = [90,210].map(y => ({ text: "4000 mm", center: {x:120,y:y+8} }));
  const result = await dimensionGeometry(operators(data), identity, labels.map(l=>l.center));
  assert.equal(result.issue, null);
  const matched = matchDimensions(labels,result.lines,600,600);
  assert.equal(matched.candidates.length,0);
  assert.ok(matched.issue);
});

test("two short spans inferred only from long crossings require endpoint review", async () => {
  const data = [90,210].flatMap(y => [
    0,20,y,1,30,y,
    0,20,y-50,1,20,y+50, 0,30,y-50,1,30,y+50,
  ]);
  const labels = [90,210].map(y => ({ text: "50", center: {x:25,y:y+5} }));
  const geometry = await dimensionGeometry(operators(data), identity, labels.map(l=>l.center));
  const result = matchDimensions(labels,geometry.lines,600,600,true);
  assert.ok(result.reviewReason || result.issue);
});

const chain = [1300, 610, 2770, 200, 2065, 200];
const rows = [160, 594];
function repeatedRows(padding: number, hatch = false) {
  const labels: {text: string; center: {x: number; y: number}}[] = [];
  const paths = rows.map(y => {
    let x = 100;
    const path = [0, x, y - 4, 1, x, y + 4];
    for (const mm of chain) {
      const end = x + mm / 20;
      labels.push({ text: String(mm), center: { x: (x + end) / 2, y: y - 5 } });
      path.push(0, end, y - 4, 1, end, y + 4);
      x = end;
    }
    return [20, [[0, 100, y, 1, x, y, ...path]]];
  });
  const fnArray = Array(padding).fill(hatch ? 91 : 2);
  const argsArray = Array(padding).fill(hatch ? [20, [[0, 55, 300, 1, 60, 305]]] : [1]);
  fnArray.push(91, 91);
  argsArray.push(...paths);
  return { labels, list: {fnArray, argsArray} as Parameters<typeof dimensionGeometry>[0] };
}

for (const [name, padding, hatch] of [
  ["two paths", 0, false], ["372118 operators", 372116, false], ["dense strokes", 110000, true],
] as const) test("stacked CAD chains keep each shared endpoint with " + name, async () => {
  const {labels, list} = repeatedRows(padding, hatch);
  const geometry = await dimensionGeometry(list, identity, labels.map(l => l.center));
  const result = matchDimensions(labels, geometry.lines, 800, 800, true);
  assert.equal(result.candidates.length, 12, geometry.issue ?? result.issue ?? "missing spans");
  assert.ok(result.reviewReason);
  for (const [i, y] of rows.entries()) {
    let x = 100;
    for (const [j, mm] of chain.entries()) {
      const candidate = result.candidates[i * chain.length + j];
      assert.equal(candidate.knownDistanceMm, mm);
      assert.deepEqual(candidate.points, [x, x + mm / 20].map(v => ({x: v / 800, y: y / 800})));
      x += mm / 20;
    }
  }
});

test("invisible witnesses cannot calibrate, restored visible paths still work", async () => {
  const path = [20, [[0,10,100,1,210,100, 0,10,90,1,10,110, 0,210,90,1,210,110]]];
  const label = labelAt("6000 mm",110,95);
  const clip = (x: number) => [28, [[0,x,0,1,240,0,1,240,150,1,x,150,3]]];
  async function check(fnArray: number[], argsArray: unknown[]) {
    const result = await dimensionGeometry({fnArray, argsArray} as Parameters<typeof dimensionGeometry>[0], identity, [label.center]);
    assert.equal(result.issue, null);
    return matchDimensions([label], result.lines, 300, 300).candidates.length;
  }
  for (const type of [29,30]) {
    assert.equal(await check([10,type,91,91,11],[null,null,clip(20),path,null]),0);
    assert.equal(await check([10,type,91,91,11],[null,null,clip(0),path,null]),1);
  }
  const transparent = [[["CA",0]]];
  assert.equal(await check([10,9,91,11],[null,transparent,path,null]),0);
  assert.equal(await check([10,9,91,11,91],[null,transparent,path,null,path]),1);
});

test("dense wall crossings cannot corroborate a scale just by matching two text ratios", () => {
  const labels = [labelAt("6000 mm",160,139), labelAt("9000 mm",190,199)];
  const lines = [145,205].flatMap((y,i) => {
    const end = i ? 280 : 220;
    return [{a:{x:100,y},b:{x:end,y}},
      ...[100,end].map(x => ({a:{x,y:y-25},b:{x,y:y+25}}))];
  });
  assert.ok(matchDimensions(labels,lines,600,600,false,true).reviewReason);
  assert.equal(matchDimensions([labelAt("6000 mm",150,95)], makeSpan(-10,310,100),600,600).candidates.length,0);
});

test("dense operator ceiling and cancellation still refuse partial chains", async () => {
  const {labels, list} = repeatedRows(400_000);
  const centers = labels.map(l => l.center);
  assert.deepEqual((await dimensionGeometry(list,identity,centers)).lines,[]);
  const controller = new AbortController();
  const run = dimensionGeometry(repeatedRows(372116).list,identity,centers,controller.signal);
  setTimeout(() => controller.abort(), 5);
  await assert.rejects(run,{name:"AbortError"});
});

test("polygon clips preserve visible spans and reject spans crossing a notch or hole", async () => {
  const label = labelAt("6000 mm", 110, 95);
  const path = [20, [[0,10,100,1,210,100, 0,10,90,1,10,110, 0,210,90,1,210,110]]];
  const outer = [0,0,0,1,240,0,1,240,150,1,0,150,3];
  const hole = [0,70,80,1,150,80,1,150,120,1,70,120,3];
  const notch = [0,0,0,1,240,0,1,240,150,1,150,150,1,150,80,1,70,80,1,70,150,1,0,150,3];
  const offRowNotch = [0,0,0,1,240,0,1,240,150,1,150,150,1,150,125,1,70,125,1,70,150,1,0,150,3];
  for (const [rule, outline, count] of [
    [30, [...outer, ...hole], 0],
    [29, [...outer, ...outer], 1],
    [30, [...outer, ...outer], 0],
    [30, notch, 0],
    [30, offRowNotch, 1],
  ] as const) {
    const result = await dimensionGeometry({
      fnArray: [10,rule,91,91,11],
      argsArray: [null,null,[28,[outline]],path,null],
    } as Parameters<typeof dimensionGeometry>[0], identity, [label.center]);
    assert.equal(result.issue, null);
    assert.equal(matchDimensions([label], result.lines, 300, 300).candidates.length, count);
  }
});

test("crowded-row matching does not spend its comparison budget on distant labels", async () => {
  const { labels, list } = repeatedRows(0);
  for (let i = 0; i < 175; i++) {
    labels.push(labelAt("6000 mm", 120, 300));
  }
  for (let i = 0; i < 12000; i++) {
    list.fnArray.push(91);
    list.argsArray.push([20, [[0, 108, 316, 1, 140, 316]]]);
  }
  const result = await crowdedDimensionRows(list, identity, labels);
  assert.deepEqual(result.flat().map(span => span.text), [...chain, ...chain].map(String));
});
