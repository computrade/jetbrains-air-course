# Design: Daily change (US-2)

**Status:** Approved
**Approved by:** Yuval Ishay 2026-12-01
**Requirements:** [US-2 Daily change](../requirements.md), building on R2 Portfolio page, R3 Prices, R4 Demo data (numbers add up) and R5 Language and currency.
**Branch:** based on `daily-change-and-allocation`; worktree branch `daily-change`; one session builds the whole story (contract, back end, front end) in its own Git worktree. US-3 (`allocation`) is built in parallel in another worktree.

## 1. Summary

The portfolio table gets a **Daily change** column right after Return (%): for each priced stock, how much its value moved since the previous close, in dollars and percent ("$120.50 (1.23%)"), and the whole portfolio's move in dollars on the Total row. The previous close is the `pc` field of the Finnhub quote we already load, so there is no new call. The back end does the math in `PortfolioCalculator` and returns it in `GET /api/portfolio`; the front end only formats it.

## 2. Scope

- **In:** previous close in `Quote` and `FinnhubPriceService`; daily change per position and in total in the calculator; new fields on `Position` and `PortfolioTotals` in the contract; the new column, its Cash and Total cells and colours; tests on both sides.
- **Out:** % of portfolio (US-3, `docs/design/allocation.md`); a daily-change summary card (not asked for; a later story); intraday charts; any new table or migration; any change to `GET /api/portfolio/summary`.

## 3. Decisions

| # | Decision | Why | Alternatives considered |
| --- | --- | --- | --- |
| D1 | **Previous close from Finnhub's `pc`** in the same `/quote` response we already call; `Quote` gets a third field, `previousClose` | US-2: "the previous close from our price source". No extra call, so the free plan limit (60/min) and the 60-second cache stay as they are | Finnhub's `d` / `dp` (its own change figures: rounded on their side, and wouldn't match our cent-rounded prices); a second endpoint such as candles (more calls) |
| D2 | **Add the fields to `GET /api/portfolio`** (`Position.dailyChange`, `Position.dailyChangePct`, `PortfolioTotals.totalDailyChange`) | It is a table column: same rows, same quotes, same request, so the column always agrees with Current price | A separate endpoint (two calls for one table, could use different quotes) |
| D3 | **Round the previous close to cents once**, as the current price already is; then everything is exact: daily change ($) = (current price − previous close) × shares | Same rule as the rest of the calculator, so the column and its total add up to the cent (R4) | Use the raw `pc` (the dollar figures would not match prices shown to two decimals) |
| D4 | **Daily change (%) = (current price − previous close) ÷ previous close × 100**, rounded once, `HALF_UP`, two decimals | The percent move of the stock is the percent move of the position (shares don't change during the day) | Divide by the position's value at the previous close (same result, more steps) |
| D5 | **Total row in dollars only** = the sum of the positions' daily change; no total percent | US-2: "The Total row shows the whole portfolio's move today, in dollars." | A total percent (not asked for; would need a definition with cash) |
| D6 | **Price unavailable → no daily change**, left out of the total (US-2). **Price available but no usable previous close** (`pc` missing, `0` or negative) → the price shows as usual, the Daily change cell is empty and left out of the daily total only; P&L and the other totals are unaffected | A missing `pc` must not hide a good current price; the stock keeps its place in every other total | Treat the whole price as unavailable (throws away a good price); show `$0.00` (claims a move of zero) |
| D7 | **Money and percent as strings** (`Money`, `Percent`), as in the portfolio design | Exact to the cent; no floating point in the browser | JSON numbers |
| D8 | **Colour by the sign of the dollar change**: green up, red down, none at zero | US-2: "Green when up, red when down"; the dollar and percent always have the same sign | Colour by percent (same result, but the dollar value is the one in the Total row too) |

## 4. API contract changes (`backend/api/openapi.yaml`)

**Not edited yet.** The `daily-change` session makes this change first, on its own branch, before any code. Only the `Position` and `PortfolioTotals` schemas change; no new path.

| Schema | Field | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| `Position` | `dailyChange` | `Money`, nullable | no | (current price − previous close) × shares; null when the price or the previous close is unavailable |
| | `dailyChangePct` | `Percent`, nullable | no | (current price − previous close) ÷ previous close × 100; null in the same cases |
| `PortfolioTotals` | `totalDailyChange` | `Money` | **yes** | Sum of every non-null `dailyChange`; `0.00` when there is none |

Notes for the session:

- Nullable fields use the same `oneOf: [Money, {type: 'null'}]` form as `currentPrice` and `pnl`.
- Making `totalDailyChange` required adds an argument to the generated `PortfolioTotals` constructor: update `PortfolioService` and every test that builds a `PortfolioTotals`.
- Add a sentence to the `PortfolioTotals` description: positions without a daily change are left out of `totalDailyChange`.

Example (one position):

```json
{
  "symbol": "AAPL", "shares": 58, "buyPrice": "172.40", "currentPrice": "231.15",
  "positionValue": "13406.70", "pnl": "3407.50", "returnPct": "34.08",
  "dailyChange": "120.64", "dailyChangePct": "0.91", "priceStatus": "OK"
}
```

(previous close 229.07: 2.08 × 58 = 120.64; 2.08 ÷ 229.07 × 100 = 0.908… → 0.91)

## 5. Data model and migrations

None. Previous closes come from the price source and are never stored.

## 6. External services

**Finnhub quote API, free plan** — no new call. The existing `GET /quote?symbol=<SYMBOL>` response already contains `pc` (previous close); we now read it next to `c` and `t`.

- Limits: unchanged (60 calls a minute; the 60-second per-symbol cache now holds the previous close too).
- `pc` missing, `null`, `0` or negative: the quote is still valid (if `c` and `t` are); `previousClose` is empty (D6). Logged at debug level only, not as a warning, so a holiday or a new listing doesn't fill the log.
- Outside market hours `pc` is the close of the trading day before the last one, so after the close and over the weekend the column shows the last trading day's move. See section 14.
- All other failures are unchanged: the whole price is unavailable.

## 7. Back end

All changes inside `backend/`:

- `prices.Quote` gets `previousClose` (BigDecimal, nullable). Every place that creates a `Quote` (service and tests) passes it.
- `prices.FinnhubPriceService` reads `pc` into `previousClose` (D6 rules). Nothing else changes: cache, header, timeouts and logging stay as they are; the key is still never logged.
- `portfolio.PortfolioCalculator` (plain Java, BigDecimal, scale 2, `HALF_UP`):
  - `Holding` gets `previousClose`.
  - `PricedPosition` gets `dailyChange` and `dailyChangePct` (null when unpriced or no previous close).
  - `Result` gets `totalDailyChange` (sum of the non-null daily changes, starting at `0.00`).
  - Previous close rounded to cents once (D3); the percent rounded once (D4).
  - `summarize` and the summary cards are not affected.
- `portfolio.PortfolioService.load` passes `quote.previousClose()` into each `Holding`; `toPosition` sets `dailyChange` / `dailyChangePct` with `toPlainString()` when not null; `toPortfolio` passes `totalDailyChange` to `PortfolioTotals`.
- `PortfolioController` and `SecurityConfig`: no change.

## 8. Front end

All changes inside `frontend/`:

- Regenerate the typed client (`npm run generate:api`).
- `PortfolioPage.tsx`, `PortfolioTable`: a new **Daily change** header right after **Return (%)**, and a matching cell in every row:

| Row | Cell | Colour |
| --- | --- | --- |
| Priced stock with `dailyChange` | `formatMoney(dailyChange)` + ` (` + `formatPercent(dailyChangePct)` + `)`, e.g. `$120.50 (1.23%)`, `-$80.10 (-0.75%)` | `signClass(dailyChange)` |
| Price unavailable, or `dailyChange` null | empty | none |
| Cash | empty | none |
| Total | `formatMoney(totals.totalDailyChange)` | `signClass(totals.totalDailyChange)` |

- Formatting only, with the existing `formatMoney`, `formatPercent` and `signClass`; no arithmetic in the browser. If the two-part text gets long, a small display helper in `format.ts` may join the two strings, but it must not compute anything.
- `styles.css`: only if the column needs `white-space: nowrap` so "$120.50 (1.23%)" stays on one line.
- `SummaryCards` is not touched.

## 9. Security and secrets

- No new endpoint and no new parameter: the user still comes from the session, so each investor sees only their own daily change (R2).
- No new secrets. The Finnhub key rules (`docs/design/portfolio.md`, D7) still apply; the change only reads one more field from the response body.

## 10. Errors and fallbacks

| Situation | What the user sees | What the log records |
| --- | --- | --- |
| A price is unavailable | "Price unavailable", empty Daily change, left out of the daily total (and the other totals, as today) | One warning per failed symbol (existing) |
| Price available, no usable previous close | Price, value, P&L and return as usual; empty Daily change; left out of the daily total only | A debug line with the symbol |
| No price at all | Every Daily change empty; Total row `$0.00`, no colour | As today |
| Market closed / weekend | The last trading day's move (see section 14) | Nothing |
| Portfolio call fails or returns `401` | As today | As today |

## 11. Tests

- `FinnhubPriceServiceTest` (`MockRestServiceServer`): `pc` read into `previousClose`; `pc` missing or `0` → quote still present with empty previous close; the cached quote keeps its previous close.
- `PortfolioCalculatorTest` (unit): daily change ($) and (%) to the cent; previous close rounded to cents before the math; percent rounded half up; a fall gives negative values; unpriced position → nulls, left out of the total; priced position without previous close → nulls, left out of the daily total but still in total value and P&L; total daily change = sum of the rows; nothing priced → `0.00`; existing summary results unchanged.
- `PortfolioServiceTest` (stubbed `PriceService` and repositories): mapping to `Position.dailyChange` / `dailyChangePct` and `PortfolioTotals.totalDailyChange`, two-decimal strings, nulls left unset.
- `PortfolioControllerTest` (web slice): the JSON contains the new fields; `401` unchanged.
- Front end (Vitest + Testing Library, mocked `apiClient`): column order with Daily change right after Return (%); "$120.50 (1.23%)" style text; green / red / no colour at zero; empty cell for an unavailable price and for a null daily change; empty Cash cell; Total row value and colour.
- No test calls Finnhub or needs `FINNHUB_API_KEY`.

## 12. Standing rules

- [x] Contract first: `backend/api/openapi.yaml` changes before any code (first step of the session, on `daily-change`).
- [x] The back end does all money math (BigDecimal, 2 decimals); the front end only displays.
- [x] Secrets come from environment variables only: never committed, logged, returned by the API or sent to the browser.
- [x] Tests never call outside services.
- [x] English UI and data; US dollars only.

## 13. Implementation plan

One session, in its own worktree on branch `daily-change`, created from `daily-change-and-allocation` after this design is approved and committed. It changes `backend/api/openapi.yaml`, `backend/` and `frontend/`, and nothing in `docs/`.

1. **Contract:** add `dailyChange`, `dailyChangePct` and `totalDailyChange` to `backend/api/openapi.yaml` (section 4); regenerate both sides (Gradle build; `npm run generate:api`) and check the generated `Position`, `PortfolioTotals` and `schema.d.ts`.
2. **Prices:** add `previousClose` to `Quote` and read `pc` in `FinnhubPriceService`, with its tests first.
3. **Calculator:** add the daily change to `Holding`, `PricedPosition` and `Result`, with its unit tests first.
4. **Service:** pass the previous close in `load`; map the new fields; fix the `PortfolioTotals` constructor calls. Service and controller tests. Run `.\gradlew.bat test` in `backend/`.
5. **Front end:** the Daily change column in `PortfolioTable` (header, rows, empty Cash cell, Total cell) and its tests. Run `npm test`, `npm run lint` and `npm run typecheck` in `frontend/`.

**Working in parallel with US-3 (`allocation`).** Both stories change the same places (`Position` and `PortfolioTotals` in `openapi.yaml`, `PricedPosition` / `Result`, `PortfolioService`, the table in `PortfolioPage.tsx` and its tests). This session only builds its own story on its own branch and doesn't merge or rebase. Both branches are merged into `daily-change-and-allocation` afterwards, and the conflicts are resolved there, with the column order from section 14.

## 14. Open questions

- **Column order once both stories are merged:** Dana asks for both Daily change and % of portfolio "after Return (%)". On its own branch each column sits right after Return (%).
- Answer: Return (%), Daily change, % of portfolio (story order), agreed with Dana.
- **Market closed / weekend:** Finnhub's `pc` is the close of the day before the last trading day, so on Saturday the column shows Friday's move. 
- Answer: OK; it is "the last trading day's move", which is what a broker shows. A label such as "Daily change (last trading day)" only if Dana asks.
  
- **Price but no previous close (D6):** show the price and leave Daily change empty and out of the daily total, with no extra warning. 
- Answer: yes; it is rare (holidays, new listings) and the other totals are correct.
- **Daily change in the summary cards:** not asked for in US-2. 
- Answer: leave it out; a later story if Dana wants it.

## 15. Review log

| Date | Who | Change |
| --- | --- | --- |
| 2026-12-01 | AI agent, with the architect | First draft from US-2 in `docs/requirements.md` and `docs/design/TEMPLATE.md`. The `openapi.yaml` change is listed in section 4 and made by the `daily-change` session. Status: In review |
 |2026-12-01 | Yuval Ishay | Approved design.|