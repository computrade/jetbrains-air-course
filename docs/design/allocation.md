# Design: % of portfolio (US-3)

**Status:** Approved
**Approved by:** Yuval Ishay 2026-12-01
**Requirements:** [US-3 % of portfolio](../requirements.md), building on R2 Portfolio page, R3 Prices, R4 Demo data (numbers add up) and R5 Language and currency.
**Branch:** based on `daily-change-and-allocation`; worktree branch `allocation`; one session builds the whole story (contract, back end, front end) in its own Git worktree. US-2 (`daily-change`) is built in parallel in another worktree.

## 1. Summary

The portfolio table gets a **% of portfolio** column right after Return (%): each priced stock's position value, and the cash, as a percentage of the total value (cash + priced positions); the Total row shows 100.00%. The back end computes the percentages in `PortfolioCalculator` so that the column always adds up to exactly 100.00%, and returns them in `GET /api/portfolio`; the front end only formats them. No new price data and no new call.

## 2. Scope

- **In:** the allocation math in the calculator; new fields on `Position`, `Portfolio` and `PortfolioTotals` in the contract; the new column with its Cash and Total cells; tests on both sides.
- **Out:** daily change (US-2, `docs/design/daily-change.md`); a "too concentrated" warning or limit (not asked for); allocation by sector or a pie chart (charts are out of scope); any new table or migration; any change to `GET /api/portfolio/summary`.

## 3. Decisions

| # | Decision | Why | Alternatives considered |
| --- | --- | --- | --- |
| D1 | **Add the fields to `GET /api/portfolio`** (`Position.portfolioPct`, `Portfolio.cashPct`, `PortfolioTotals.totalPct`) | It is a table column computed from the table's own values: same request, same quotes, always consistent with Position value | A separate endpoint (two calls for one table, could use different quotes) |
| D2 | **Denominator = the table's Total value** (`totals.totalValue` = cash + value of every priced position) | US-3: "position value as a percentage of the total value (positions plus cash)"; unpriced positions are left out "as in the totals" | Include unpriced positions at cost (mixes cost with market value; would not match the Total row) |
| D3 | **Rows add up to exactly 100.00%** using the largest-remainder method: each row's exact share is cut to two decimals, then the missing hundredths (0.01 each) go to the rows with the largest cut-off remainder; ties go to the earlier row (positions in symbol order, Cash last) | US-3 asks for a Total of 100.00% and R4 says the numbers must add up; plain rounding can give 99.99% or 100.01% in the rows under a "100.00%" total | Round each row `HALF_UP` and still show 100.00% (simpler, and each row is its own rounding, but the column may not add up to the Total); show the real sum of the rounded rows in Total (could show 99.99%) |
| D4 | **Total row value comes from the back end** (`totals.totalPct`, `"100.00"`), not hard-coded in the browser | US-3: "All math in the back end; the browser only shows it." The back end also decides when it is empty (D5) | Hard-code "100.00%" in the front end (puts a rule in the browser) |
| D5 | **Total value of zero** (no cash and no priced position) → every percentage is null and the column is empty, including Cash and Total | Avoids dividing by zero; there is no allocation to show | Show 0.00% everywhere (a Total of 0.00% contradicts "100.00%") |
| D6 | **Percent as a string** (`Percent`, two decimals, no % sign), as in the portfolio design | Exact; no floating point in the browser | JSON numbers |
| D7 | **No colour** in this column | It is a share of the portfolio, not a gain or loss; green/red would read as performance | Colour by size (not asked for) |

## 4. API contract changes (`backend/api/openapi.yaml`)

**Not edited yet.** The `allocation` session makes this change first, on its own branch, before any code. No new path.

| Schema | Field | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| `Position` | `portfolioPct` | `Percent`, nullable | no | Position value ÷ total value × 100 (D3); null when the price is unavailable or the total value is zero |
| `Portfolio` | `cashPct` | `Percent`, nullable | no | Cash ÷ total value × 100 (D3); null when the total value is zero |
| `PortfolioTotals` | `totalPct` | `Percent`, nullable | no | `"100.00"`; null when the total value is zero |

Notes for the session:

- Nullable fields use the same `oneOf: [Percent, {type: 'null'}]` form as `returnPct`.
- The three fields are optional, so the generated constructors don't change.
- Add a sentence to the `Portfolio` description (or the field descriptions): the priced positions' `portfolioPct` and `cashPct` add up to exactly `totalPct`.

Example (three rows of $100.00 each, total $300.00; each exact share is 33.333…%, cut to 33.33; the missing 0.01 goes to the first row):

```json
{
  "positions": [
    { "symbol": "AAPL", "positionValue": "100.00", "portfolioPct": "33.34", "...": "..." },
    { "symbol": "KO",   "positionValue": "100.00", "portfolioPct": "33.33", "...": "..." }
  ],
  "cash": "100.00",
  "cashPct": "33.33",
  "totals": { "totalValue": "300.00", "totalPnl": "…", "excludedPositions": 0, "totalPct": "100.00" }
}
```

## 5. Data model and migrations

None. The percentages are computed from the existing `positions` and `cash_accounts` data and the latest prices.

## 6. External services

None new, and no change to the Finnhub calls. The column uses the position values the table already has (`docs/design/portfolio.md`, section 6).

## 7. Back end

All changes inside `backend/`:

- `portfolio.PortfolioCalculator` (plain Java, BigDecimal, no Spring, no I/O):
  - `PricedPosition` gets `portfolioPct` (null when unpriced or when the total value is zero).
  - `Result` gets `cashPct` and `totalPct`.
  - After the existing loop (which gives the total value), a second step computes the shares with the largest-remainder rule (D3): exact share = value × 100 ÷ total value (enough scale, e.g. 10, `RoundingMode.DOWN`); cut to two decimals with `DOWN`; the number of hundredths missing to reach 100.00 is given one each to the rows with the largest remainder, ties in row order (positions by symbol, Cash last). All values are ≥ 0, so cutting down is safe.
  - `totalPct` = `100.00` when the total value is above zero, otherwise null, and all row shares null (D5).
  - `calculate`'s other results and `summarize` do not change.
- `portfolio.PortfolioService`: `toPosition` sets `portfolioPct`; `toPortfolio` sets `cashPct` and `totals.totalPct`, all with `toPlainString()` when not null.
- `PortfolioController`, `SecurityConfig` and the prices package: no change.

## 8. Front end

All changes inside `frontend/`:

- Regenerate the typed client (`npm run generate:api`).
- `PortfolioPage.tsx`, `PortfolioTable`: a new **% of portfolio** header right after **Return (%)**, and a matching cell in every row:

| Row | Cell |
| --- | --- |
| Priced stock | `formatPercent(portfolioPct)`, e.g. `13.57%` |
| Price unavailable, or `portfolioPct` null | empty |
| Cash | `formatPercent(cashPct)`, or empty when null |
| Total | `formatPercent(totals.totalPct)`, i.e. `100.00%`, or empty when null |

- No colour (D7). Formatting only, with the existing `formatPercent`; no arithmetic in the browser.
- `SummaryCards` is not touched.

## 9. Security and secrets

- No new endpoint and no new parameter: the user still comes from the session, so each investor sees only their own allocation (R2).
- No new secrets; nothing new is logged.

## 10. Errors and fallbacks

| Situation | What the user sees | What the log records |
| --- | --- | --- |
| A price is unavailable | "Price unavailable", empty % of portfolio; the other rows are shares of the smaller total and still add up to 100.00% | One warning per failed symbol (existing) |
| No price at all, some cash | Every stock empty; Cash 100.00%; Total 100.00% | As today |
| No price and no cash (total value zero) | The whole column empty | Nothing new |
| Portfolio call fails or returns `401` | As today | As today |

## 11. Tests

- `PortfolioCalculatorTest` (unit): shares to two decimals; rows + cash add up to exactly 100.00 in a case where plain rounding would give 99.99 (e.g. three equal rows) and one where it would give 100.01; tie goes to the earlier row, Cash last; an unpriced position is null and left out of the denominator; cash only → Cash 100.00; total value zero → every share null and `totalPct` null; existing table and summary results unchanged.
- `PortfolioServiceTest` (stubbed `PriceService` and repositories): mapping to `Position.portfolioPct`, `Portfolio.cashPct` and `PortfolioTotals.totalPct`; two-decimal strings; nulls left unset.
- `PortfolioControllerTest` (web slice): the JSON contains the new fields; `401` unchanged.
- Front end (Vitest + Testing Library, mocked `apiClient`): column order with % of portfolio right after Return (%); formatted values in the stock, Cash and Total rows; empty cell for an unavailable price; empty Cash and Total when null; no `gain` / `loss` class on the column.
- No test calls Finnhub or needs `FINNHUB_API_KEY`.

## 12. Standing rules

- [x] Contract first: `backend/api/openapi.yaml` changes before any code (first step of the session, on `allocation`).
- [x] The back end does all money math (BigDecimal, 2 decimals); the front end only displays.
- [x] Secrets come from environment variables only: never committed, logged, returned by the API or sent to the browser.
- [x] Tests never call outside services.
- [x] English UI and data; US dollars only.

## 13. Implementation plan

One session, in its own worktree on branch `allocation`, created from `daily-change-and-allocation` after this design is approved and committed. It changes `backend/api/openapi.yaml`, `backend/` and `frontend/`, and nothing in `docs/`.

1. **Contract:** add `portfolioPct`, `cashPct` and `totalPct` to `backend/api/openapi.yaml` (section 4); regenerate both sides (Gradle build; `npm run generate:api`) and check the generated `Position`, `Portfolio`, `PortfolioTotals` and `schema.d.ts`.
2. **Calculator:** the allocation step in `PortfolioCalculator` and the new record fields, with its unit tests first.
3. **Service:** map the new fields. Service and controller tests. Run `.\gradlew.bat test` in `backend/`.
4. **Front end:** the % of portfolio column in `PortfolioTable` (header, rows, Cash cell, Total cell) and its tests. Run `npm test`, `npm run lint` and `npm run typecheck` in `frontend/`.

**Working in parallel with US-2 (`daily-change`).** Both stories change the same places (`Position` and `PortfolioTotals` in `openapi.yaml`, `PricedPosition` / `Result`, `PortfolioService`, the table in `PortfolioPage.tsx` and its tests). This session only builds its own story on its own branch and doesn't merge or rebase. Both branches are merged into `daily-change-and-allocation` afterwards, and the conflicts are resolved there, with the column order from section 14.

## 14. Open questions

- **Column order once both stories are merged:** Dana asks for both Daily change and % of portfolio "after Return (%)". On its own branch each column sits right after Return (%).
- Answer: Return (%), Daily change, % of portfolio (story order), agreed with Dana.
- **Rounding so the column adds up (D3):** largest remainder, so a row can show 0.01 more than its own rounding would. 
- Answer: yes; a column that adds up to the 100.00% Total matters more to Dana (R4) than each row's last digit.
- **Unpriced positions:** left out of the denominator, so the other rows grow a little while a price is missing.
- Answer: yes, same rule as the totals; the existing price warning already explains it.
- **A concentration warning** (e.g. a stock above 25%): not asked for. 
- Answer: leave it out; a later story if Dana wants it.

## 15. Review log

| Date | Who | Change |
| --- | --- | --- |
| 2026-12-01 | AI agent, with the architect | First draft from US-3 in `docs/requirements.md` and `docs/design/TEMPLATE.md`. The `openapi.yaml` change is listed in section 4 and made by the `allocation` session. Status: In review |
| 2026-12-01 | Yuval Ishay | Approved Design |
