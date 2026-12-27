import assert from "node:assert/strict";
import test from "node:test";
import {
  priceSheet,
  samplePricedSheet,
  sheetCsv,
  sheetMaterials,
  steps,
} from "./sheet-takeoff";

test("five independent steps finish with the reviewed sheet", () => {
  assert.deepEqual(steps, [
    "scale",
    "fixtures",
    "route",
    "materials",
    "takeoff",
  ]);
  assert.deepEqual(sheetMaterials(["bath"], 0), []);
  assert.deepEqual(sheetMaterials([], 5000), []);
  const rows = sheetMaterials(["bath", "floor_waste", "bath"], 5410);
  assert.deepEqual(
    rows.map((r) => [r.label, r.quantity]),
    [
      ["Bath", 2],
      ["Floor waste", 1],
      ["Shared pipe runs", 5.41],
    ],
  );
  const sheet = priceSheet(rows, {
    rates: { Bath: "12.35", "Shared pipe runs": "2.50" },
    extras: [{ label: "Bend", quantity: "3", rate: "1.05" }],
  })!;
  assert.equal(sheet.missing, 1);
  assert.equal(sheet.total, 4138);
  assert.match(
    sheetCsv(sheet, 'Bo, "A"', 14),
    /"Bo, ""A""","14","Priced items only".*"41.38"/,
  );
});
test("do not export invalid rates, partial fittings or spreadsheet formulae", () => {
  const rows = sheetMaterials(["basin"], 1000);
  for (const rate of ["-1", "1.005", "1e10", "abc"])
    assert.equal(
      priceSheet(rows, { rates: { Basin: rate }, extras: [] }),
      null,
    );
  assert.equal(
    priceSheet(rows, {
      rates: {},
      extras: [{ label: "", quantity: "0.5", rate: "" }],
    }),
    null,
  );
  const priced = priceSheet(rows, {
    rates: { Basin: "0" },
    extras: [{ label: "=1+2", quantity: "1", rate: "" }],
  })!;
  assert.equal(priced.missing, 2);
  assert.match(sheetCsv(priced, "plan", 1), /"'=1\+2"/);
});

import {
  encodeFittings,
  restoreFittings,
  quantitiesOnly,
  fittingKey,
} from "./sheet-takeoff";

test("quantity-only export omits money, even after leaving the rate editor", () => {
  const draft = quantitiesOnly({
    rates: { Basin: "12" },
    extras: [{ label: "Bend", quantity: "3", rate: "4" }],
  });
  const rows = sheetMaterials(["basin", "basin"], 5410);
  const csv = sheetCsv(priceSheet(rows, draft)!, "A202", 14);
  assert.equal(csv.split("\r\n").length, 4);
  assert.match(csv, /"Bend","3","each"/);
  assert.match(csv, /"Shared pipe runs","5.41","m"/);
  assert.doesNotMatch(csv, /GST|Rate|AUD|Total|0\.00|Priced/);
});
test("reopen fittings only for the same account and reviewed drawing geometry", () => {
  const key = fittingKey("a", "p", "f", 14);
  for (const candidate of [
    fittingKey("b", "p", "f", 14),
    fittingKey("a", "q", "f", 14),
    fittingKey("a", "p", "g", 14),
    fittingKey("a", "p", "f", 15),
  ])
    assert.notEqual(key, candidate);
  const draft = {
    rates: { Bath: "888" },
    extras: [{ label: "Tee", quantity: "2", rate: "999" }],
  };
  const raw = encodeFittings("first", draft);
  assert.doesNotMatch(raw, /888|999/);
  assert.deepEqual(restoreFittings("first", raw), quantitiesOnly(draft));
  assert.deepEqual(restoreFittings("changed", raw).extras, []);
  assert.throws(() =>
    restoreFittings("first", '{"source":"first","rows":[null]}'),
  );
});

test("sample pricing labels the export and leaves unpriced fittings out of the subtotal", () => {
  const rows = sheetMaterials(["basin", "basin"], 5410);
  const draft = {
    rates: { Basin: "320.00" },
    extras: [{ label: "Bend", quantity: "3", rate: "25" }],
  };
  const sample = samplePricedSheet(rows, draft.extras)!;
  assert.equal(sample.total, 9895);
  assert.equal(sample.missing, 1);
  assert.equal(sample.lines.at(-1)?.cents, null);
  const csv = sheetCsv(sample, "A202", 14);
  assert.match(csv, /"Sample rate AUD"/);
  assert.match(csv, /"Sample subtotal \(priced items only\)".*"98.95"/);
  assert.match(sheetCsv(priceSheet(rows, draft)!, "A202", 14), /"320.00"/);
});
