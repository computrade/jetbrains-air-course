# Design: Charts (US-4)

**Status:** Approved
**Approved by:** Yuval Ishay, 2026-12-03
**Requirements:** [US-4 Charts](../requirements.md), building on R2 Portfolio page, R3 Prices, R5 Language and currency, US-3 % of portfolio, and Dana's spreadsheet (`docs/dana-charts.png`).
**Branch:** `cash-bug-fixed` → `charts`; one front-end session builds the whole story.

## 1. Summary

The portfolio page gets three charts, as in Dana's spreadsheet: **Position value** (vertical bars, stocks and Cash, largest first), **Portfolio share** (a pie, stocks and Cash) and **Return (%)** (horizontal bars around zero, best first, green and red). Every number already comes from `GET /api/portfolio`, so the contract and the back end don't change; the front end only draws, with Recharts.

## 2. Scope

- **In:** a `PortfolioCharts` component on the portfolio page; a pure `chartData.ts` module that turns the portfolio response into chart rows; the Recharts dependency; tests.
- **Out:** any change to `backend/api/openapi.yaml` or `backend/`; history or price-over-time charts (we have no price history); charts on the home page; export of the charts; new colours or a theme switch.

## 3. Decisions

| # | Decision | Why | Alternatives considered |
| --- | --- | --- | --- |
| D1 | **No contract change.** The charts read the `Portfolio` the page already loads: `positionValue`, `portfolioPct`, `returnPct`, `cash`, `cashPct`, `priceStatus`, `totals.excludedPositions` | Same response as the table, so the charts always match it to the cent; no second call | A `/api/portfolio/charts` endpoint with pre-sorted series (a second call that could use different quotes; sorting is display, not math) |
| D2 | **Recharts `3.11.3`**, pinned exactly like the other dependencies | React components with SVG output, React 19 in its peer dependencies, tooltips and legends built in, readable for the course | Chart.js with `react-chartjs-2` (canvas: harder to test and to read in the DOM); hand-written SVG (more code to review); ECharts (large for three charts) |
| D3 | **Values stay strings from the API.** `chartData.ts` converts a string to a number only for the bar length or slice size; every label and tooltip shows the API string through `formatMoney` / `formatPercent` | US-4: "All math in the back end; the browser only draws." No rounding or adding in the browser | Compute shares or returns in the browser (breaks the rule and could differ from the table) |
| D4 | **Position value:** one bar per priced stock plus Cash, sorted by value, largest first; ties by symbol. Stocks blue (`#2563eb`), Cash grey (`#9aa5b1`) | Dana's spreadsheet; Cash is money too, but not a stock | Cash as a separate bar at the end (Dana asked for largest first) |
| D5 | **Portfolio share:** one slice per priced stock plus Cash, in the same order as D4, sized by `portfolioPct` / `cashPct`; the legend shows the symbol and the API %, e.g. `AAPL 10.79%`. Ten categorical colours for stocks, Cash grey | The slices are the % of portfolio column (US-3), which already adds up to exactly 100.00% | Slice labels on the pie (unreadable for slices under 5%) |
| D6 | **Return (%):** one bar per priced stock (no Cash), sorted best first, around a zero line; colour from the existing `signClass`: `gain` green `#1a9c3c`, `loss` red `#d62828`, zero grey | Same colours and rule as the table and the cards | A colour per stock (reads as a category, not as gain/loss) |
| D7 | **Unpriced stocks are left out** of all three charts; when `totals.excludedPositions > 0` the section shows "Excludes n position(s) with unavailable prices." | Same rule and words as the totals and the summary cards | Show them as zero (a zero bar looks like a real value) |
| D8 | **Placement:** a "Charts" section between the summary cards and the table: Position value and Portfolio share side by side, Return (%) full width below; stacked under 900px | At a glance first, the details in the table below; matches Dana's sheet layout | Charts under the table (out of sight on a laptop screen) |
| D9 | **Chart rows are built in `chartData.ts`**, a pure module with no React, tested on its own; the component only maps rows to Recharts | The sorting, filtering and colour choice are the logic worth testing; jsdom can't measure SVG size | Logic inside the component (hard to test in jsdom) |

## 4. API contract changes (`backend/api/openapi.yaml`)

None. The charts use the existing `Portfolio` schema (D1).

## 5. Data model and migrations

None.

## 6. External services

None new. No change to the Finnhub calls; the charts use the prices the page already has.

## 7. Back end

No change.

## 8. Front end

All changes inside `frontend/`:

- **Dependency:** `recharts` `3.11.3` in `dependencies`, exact version, with the updated `package-lock.json`.
- **`src/chartData.ts`** (pure functions, no React):

| Function | Input | Output |
| --- | --- | --- |
| `positionValueRows(portfolio)` | `Portfolio` | `{ label, value, display, kind: 'stock' \| 'cash' }[]`: priced stocks + Cash, sorted by value (largest first, ties by symbol); `display` = `formatMoney(...)` |
| `portfolioShareRows(portfolio)` | `Portfolio` | `{ label, value, display, kind }[]`: same order; `value` from `portfolioPct` / `cashPct`; `display` = `formatPercent(...)`; empty when `cashPct` and every `portfolioPct` are null |
| `returnRows(portfolio)` | `Portfolio` | `{ label, value, display, tone: 'gain' \| 'loss' \| undefined }[]`: priced stocks only, sorted by return (best first, ties by symbol); `tone` = `signClass(returnPct)` |

  "Priced" means `priceStatus === 'OK'` and the field the chart needs is not null.

- **`src/PortfolioCharts.tsx`**: a `<section aria-label="Portfolio charts">` with a `Charts` heading and three `<figure>`s, each with a `<figcaption>` title (Position value, Portfolio share, Return (%)):
  - Position value: Recharts `BarChart`, Y axis in dollars (`$12k` style ticks), tooltip with the label and `display`.
  - Portfolio share: `PieChart` with a legend `label display`, tooltip with the same text.
  - Return (%): `BarChart` with `layout="vertical"`, a `ReferenceLine` at zero, a `Cell` colour per `tone`, X axis ticks in %.
  - Each chart in a `ResponsiveContainer` with a fixed height (Position value and Portfolio share 300px, Return (%) 320px).
  - The excluded note (D7) under the section heading when `totals.excludedPositions > 0`.
  - No priced stock but some cash → Return (%) shows "No returns to show." in place of its chart.
  - No data at all (every row list empty) → the section shows "No chart data yet." instead of empty charts.
- **`PortfolioPage.tsx`**: render `<PortfolioCharts portfolio={state.portfolio} />` between the summary cards and the table when the portfolio loaded. Nothing else changes.
- **`styles.css`**: a `.portfolio-charts` grid (D8), using the colours already in the file.

## 9. Security and secrets

No new endpoint, parameter or secret. The charts use the logged-in investor's own portfolio response, so each investor sees only their own charts (R2, BUG-1).

## 10. Errors and fallbacks

| Situation | What the user sees | What the log records |
| --- | --- | --- |
| A price is unavailable | That stock is missing from all three charts; "Excludes 1 position(s) with unavailable prices." | As today |
| No price at all, some cash | Position value: only Cash; Portfolio share: Cash 100.00%; Return (%): empty with "No returns to show." | As today |
| No price and no cash | "No chart data yet." | Nothing new |
| Portfolio call fails or returns `401` | As today: no charts, the existing message or the login page | As today |

## 11. Tests

- `chartData.test.ts` (unit, no rendering): sort order and ties for each function; Cash included in Position value and Portfolio share, never in Return (%); an unpriced stock left out of all three; `display` strings equal the table's formatting (`$11,605.00`, `10.79%`); `tone` gain/loss/undefined for positive, negative and zero; empty lists when nothing is priced and there is no cash.
- `PortfolioCharts.test.tsx` (Vitest + Testing Library): the section, its heading and the three figure captions render; the excluded note shows only when `excludedPositions > 0`; "No chart data yet." for an empty portfolio. Give `ResponsiveContainer` a size in jsdom (stub `ResizeObserver` and the element size in `src/test/setup.ts`) so the charts render; don't assert pixel positions.
- `PortfolioPage.test.tsx`: the charts section appears between the summary cards and the table.
- All tests use the mocked `apiClient`; no test calls the back end or Finnhub.

## 12. Standing rules

- [x] Contract first: no contract change needed (D1), checked before any code.
- [x] The back end does all money math (BigDecimal, 2 decimals); the front end only displays (D3).
- [x] Secrets come from environment variables only: never committed, logged, returned by the API or sent to the browser.
- [x] Tests never call outside services.
- [x] English UI and data; US dollars only.

## 13. Implementation plan

One front-end session on branch `charts`, created from `cash-bug-fixed` after this design is approved and committed. It changes `frontend/` only.

1. **Dependency:** `npm install recharts@3.11.3 --save-exact` in `frontend/`.
2. **Chart data:** `chartData.ts` and `chartData.test.ts`, tests first.
3. **Component:** `PortfolioCharts.tsx`, its test and the jsdom size stub.
4. **Page:** place the section in `PortfolioPage.tsx`, the grid in `styles.css`, update `PortfolioPage.test.tsx`.
5. **Checks:** `npm test`, `npm run lint`, `npm run typecheck` in `frontend/`; open the page as `demo` and as `investor2`.

## 14. Open questions

- **Eleven slices in a pie** (ten stocks + Cash) is a lot for a pie chart.
- Answer: keep the pie, it's what Dana asked for and has in her sheet; the legend carries the exact %, sorted like the bars. Agreed with Dana.
- **Cash sorted among the stocks** in Position value, or always last?
- Answer: sorted by value like any bar (largest first), in grey so it stands out.
- **Where the charts go** on the page.
- Answer: between the summary cards and the table (D8).

## 15. Review log

| Date | Who | Change |
| --- | --- | --- |
| 2026-12-03 | AI agent, with the architect | First draft from US-4 in `docs/requirements.md`, `docs/dana-charts.png` and `docs/design/TEMPLATE.md`. Status: In review |
| 2026-12-03 | AI agent, review | Checked against US-4 and the contract: every field exists in `Portfolio`, so no contract change (D1). Added the empty Return (%) case and the "No chart data yet." fallback (section 10), the jsdom size stub (section 11) and ties by symbol (D4, D6) |
| 2026-12-03 | Yuval Ishay | Approved Design |
