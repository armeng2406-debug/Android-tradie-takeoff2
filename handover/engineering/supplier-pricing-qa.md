# Group C — reviewed supplier pricing

Status: **engine complete and tested; not yet mounted in the quote workspace.**

## What is authorised

Only supplier price lists the owner supplies, as CSV or pasted text. Nothing in
this feature fetches a live price, contacts a supplier, purchases material or
signs up to a paid service. There is no supplier API contract in this
repository, so "live" currently means "the last list the owner supplied".

## Contract

`lib/takeoff-core/src/supplier-price.ts`

### A row is a candidate, not a price

`SupplierPriceRow` carries the printed `price`, `currency`, `priceUnit`,
`packId`, `packQuantity`, `effectiveDate`, `expiresOn` and `taxBasis`. A row is
only usable when a human has approved that exact decision.

Approval is keyed by `supplierPriceKey(row)`, which includes supplier, SKU,
currency, unit, pack identity, pack quantity, effective date **and the price**.
If the supplier changes any of those, the approval lapses and the row must be
reviewed again.

```ts
const approved = new Set(rows.filter(isHumanApproved).map(supplierPriceKey));
resolveSupplierPrice(rows, query, { approvedKeys: approved, maxAgeDays: 365 });
```

### Outcomes

| Outcome | Meaning |
|---|---|
| `resolved` | exactly one approved, eligible row |
| `ambiguous` | more than one — the caller must choose, never the engine |
| `held` | rows matched but none eligible; returns the strongest reason and source rows |
| `no_match` | no row carries that exact SKU or description |

Hold reasons in precedence order: `blocked_row`, `unapproved_row`,
`invalid_price`, `missing_effective_date`, `unit_mismatch`, `pack_mismatch`,
`currency_mismatch`, `tax_basis_unknown`, `expired`, `not_yet_effective`,
`stale_price`, `inexact_conversion`.

### Matching

Exact SKU, or a description equal after trim, whitespace collapse and case
folding. A partial description never matches. A query with neither identifier
is refused.

### Packs

A pack or stock-length unit requires an explicit `packQuantity` in both the row
and the query. A 24-pack can never satisfy a 12-pack line.

### Conversions

Exact only, with the factor recorded on the selection:

| From | To | Factor |
|---|---|---|
| m | mm | ÷1000 |
| mm | m | ×1000 |
| pack | each | ÷ packQuantity |
| stock_lengths | m | ×1000 ÷ packQuantity (stock length in mm) |

Anything else is `unit_mismatch`. A conversion whose result is not exact at four
decimal places is `inexact_conversion` — for example 48.50 per 6 m is 8.0833…,
which is refused rather than rounded into a price.

### Stale prices

`maxAgeDays` defaults to 365. `expiresOn` is honoured. A price effective after
the review date is `not_yet_effective`.

## Quotation preparation

```ts
const lines = [{ id, materialKey, quantity: "12.5000", unit: "m", sku }];
const { priced, held } = priceQuantityLines(lines, rows, { asOf, policy });
```

`priced[].extended` is quantity × unitPrice rounded half-up to four decimals and
flagged with `rounded`. Every priced line keeps full provenance: supplier, SKU,
source row, source price, printed unit, conversion factor, currency, tax basis
and effective date. Held lines carry their hold reason and are never given a
substitute price.

## Cutting lists

`cuttingGroupsToQuantityLines(schedule.groups, skuByMaterial)` maps
`{ materialKey, purchasedMm }` to metre lines, so a cutting schedule prices from
the purchased length rather than from an estimate.

## Integration instructions

1. Parse the owner's CSV with `parsePriceList` (web feature). Rows are
   `reviewable` or `blocked`; blocked rows never reach the resolver.
2. Have the reviewer approve specific rows in the preview UI, and persist the
   set of `supplierPriceKey` values. Approval is per exact row, not per SKU.
3. Call `resolveSupplierPrice` or `priceQuantityLines` at the point of use —
   quote preparation or cutting-list pricing.
4. Surface `held` and `ambiguous` to the user with the reason and source rows.
   Do not fall back to a previous price.
5. Re-resolve on every quotation issue; do not cache a resolved price beyond the
   review date.

## Outstanding

- Approval persistence needs an approved storage contract; the key set is
  currently session-local.
- No quote workspace wiring: that source belongs to Seat 1 (PR #97/#100/#101).
- Live supplier feed and automated ordering remain blocked; see issue #53.
