import type {
  AutoRouteProposal,
  PlanCalibration,
} from "@workspace/api-client-react";
import { routeReviewKey } from "./route-review-state";

export const steps = [
  "scale",
  "fixtures",
  "route",
  "materials",
  "takeoff",
] as const;
export type Step = (typeof steps)[number];
export const titles = [
  "Scale",
  "Fixtures",
  "Route",
  "Materials",
  "Takeoff",
] as const;

export function sheetKey(
  fileId: string,
  page: number,
  calibration: PlanCalibration,
  proposal: AutoRouteProposal,
) {
  return JSON.stringify([
    fileId,
    page,
    calibration.id,
    calibration.revision,
    calibration.updatedAt,
    calibration.mmPerCoordinateUnit,
    calibration.coordinateSpaceWidth,
    calibration.coordinateSpaceHeight,
    routeReviewKey(proposal),
    proposal.distinctFixturePairs,
    proposal.obstacles.map((o) => o.review),
  ]);
}

export type Material = { label: string; quantity: number; unit: "each" | "m" };
export type Draft = {
  rates: Record<string, string>;
  extras: { label: string; quantity: string; rate: string }[];
};
export function sheetMaterials(types: string[], mm: number): Material[] {
  if (!types.length || !Number.isFinite(mm) || mm <= 0) return [];
  const counts = new Map<string, number>();
  for (const type of types) counts.set(type, (counts.get(type) ?? 0) + 1);
  return [
    ...Array.from(counts)
      .sort(([a], [b]) => a.localeCompare(b))
      .map(([type, quantity]) => ({
        label: type.replaceAll("_", " ").replace(/^./, (s) => s.toUpperCase()),
        quantity,
        unit: "each" as const,
      })),
    {
      label: "Shared pipe runs",
      quantity: Number((mm / 1000).toFixed(3)),
      unit: "m",
    },
  ];
}
export type Sheet = {
  lines: (Material & { rate: string; cents: number | null })[];
  total: number;
  missing: number;
  sample?: true;
};

export function priceSheet(items: Material[], draft: Draft): Sheet | null {
  const rows = [
    ...items.map((item) => ({ ...item, rate: draft.rates[item.label] ?? "" })),
    ...draft.extras.map((extra) => ({
      ...extra,
      label: extra.label.trim(),
      quantity: Number(extra.quantity),
      unit: "each" as const,
    })),
  ];
  if (
    !items.length ||
    rows.some(
      (row) =>
        !row.label ||
        !Number.isFinite(row.quantity) ||
        row.quantity <= 0 ||
        (row.unit === "each" && !Number.isSafeInteger(row.quantity)) ||
        row.quantity > 1000000 ||
        (row.rate !== "" && !/^\d{1,7}(\.\d{1,2})?$/.test(row.rate)),
    )
  )
    return null;
  const lines = rows.map((row) => ({
    ...row,
    cents:
      row.rate === ""
        ? null
        : Math.round(row.quantity * Math.round(Number(row.rate) * 100)),
  }));
  return {
    lines,
    total: lines.reduce((sum, row) => sum + (row.cents ?? 0), 0),
    missing: lines.filter((row) => row.cents === null).length,
  };
}
const sampleRates = new Map([
  ["Basin", "10.25"],
  ["Bath", "65.00"],
  ["Floor waste", "12.00"],
  ["Kitchen sink", "35.00"],
  ["Laundry tub", "30.00"],
  ["Shower", "25.00"],
  ["Toilet", "40.00"],
  ["Washing machine", "18.00"],
  ["Shared pipe runs", "14.50"],
]);

export function samplePricedSheet(
  items: Material[],
  extras: Draft["extras"] = [],
): Sheet | null {
  const sheet = priceSheet(items, {
    rates: Object.fromEntries(
      items.map(({ label }) => [label, sampleRates.get(label) ?? ""]),
    ),
    extras: extras.map((extra) => ({ ...extra, rate: "" })),
  });
  return sheet && { ...sheet, sample: true };
}
export function sheetCsv(sheet: Sheet, file: string, page: number) {
  const quote = (value: string | number) => {
    let s = String(value);
    if (/^[\s\x00-\x1f]*[=+@-]/.test(s)) s = "'" + s;
    return '"' + s.replaceAll('"', '""') + '"';
  };
  if (sheet.missing === sheet.lines.length) {
    return [
      ["Drawing", "Page", "Material", "Quantity", "Unit"],
      ...sheet.lines.map((l) => [file, page, l.label, l.quantity, l.unit]),
    ]
      .map((row) => row.map(quote).join(","))
      .join("\r\n");
  }
  return [
    [
      "Drawing",
      "Page",
      "Material",
      "Quantity",
      "Unit",
      sheet.sample ? "Sample rate AUD" : "Rate AUD",
      sheet.sample ? "Sample amount ex GST AUD" : "Ex GST AUD",
    ],
    ...sheet.lines.map((l) => [
      file,
      page,
      l.label,
      l.quantity,
      l.unit,
      l.rate,
      l.cents === null ? "" : (l.cents / 100).toFixed(2),
    ]),
    [
      file,
      page,
      sheet.sample
        ? sheet.missing
          ? "Sample subtotal (priced items only)"
          : "Sample total"
        : sheet.missing
          ? "Priced items only"
          : "Total",
      "",
      "",
      "",
      (sheet.total / 100).toFixed(2),
    ],
  ]
    .map((row) => row.map(quote).join(","))
    .join("\r\n");
}

export function quantitiesOnly(draft: Draft): Draft {
  return {
    rates: {},
    extras: draft.extras.map((row) => ({ ...row, rate: "" })),
  };
}

export function fittingKey(
  owner: string,
  project: string,
  file: string,
  page: number,
) {
  return JSON.stringify(["sheet-fittings-v1", owner, project, file, page]);
}

// Keep only manually added fitting names and counts. Always rebuild measured
// rows from the drawing, and never restore a review or a generated total.
export function encodeFittings(source: string, draft: Draft) {
  return JSON.stringify({
    source,
    rows: draft.extras.map(({ label, quantity }) => ({ label, quantity })),
  });
}

export function restoreFittings(source: string, raw: string | null): Draft {
  const empty: Draft = { rates: {}, extras: [] };
  if (!raw) return empty;
  const data = JSON.parse(raw);
  if (data?.source !== source) return empty;
  if (
    !Array.isArray(data.rows) ||
    !data.rows.every(
      (row: Record<string, unknown>) =>
        typeof row?.label === "string" &&
        row.label.length <= 60 &&
        typeof row.quantity === "string" &&
        row.quantity.length <= 10,
    )
  )
    throw Error("Unreadable fitting draft");
  return {
    rates: {},
    extras: data.rows.map((row: { label: string; quantity: string }) => ({
      label: row.label,
      quantity: row.quantity,
      rate: "",
    })),
  };
}
