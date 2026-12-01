# Design: Summary cards (US-1)

**Status:** Approved
**Approved by:** Yuval Ishay, 2026-12-01
**Requirements:** [US-1 Summary cards](../requirements.md), building on R2 Portfolio page, R3 Prices and R5 Language and currency.
**Branch:** `summary-cards` → `summary-cards`; both sessions work in the same project, in parallel, on the same branch

## 1. Summary

A new endpoint, `GET /api/portfolio/summary`, returns the logged-in investor's summary figures: total value, invested, P&L, return, best and worst performer. The back end does all the math with the same calculator, price cache and "left out when unavailable" rule as the portfolio table. The front end shows six cards above the table and only formats what it receives.

## 2. Scope

- **In:** the summary contract, the summary math in the back end, the six cards on the portfolio page, their colours and empty states, tests on both sides.
- **Out:** daily change, % of portfolio, charts (later user stories); any change to `GET /api/portfolio` or to the table; any new table or migration.

## 3. Decisions

| # | Decision | Why | Alternatives considered |
| --- | --- | --- | --- |
| D1 | A **separate endpoint** `GET /api/portfolio/summary` (tag `Portfolio`, operationId `getPortfolioSummary`) | The cards and the table can load and fail on their own; the existing `Portfolio` contract and its tests stay as they are | Add a `summary` field to `Portfolio` (fewer calls, but changes an approved contract and couples the two views) |
| D2 | **The same rule as the table:** a position whose price is unavailable is left out of every summary figure, including **Invested**, and counted in `excludedPositions` | US-1: "left out of the totals, as in the table". Leaving it out of Invested too keeps P&L = value − invested and Return = P&L ÷ invested consistent | Keep unavailable positions in Invested (P&L and Return would then mix priced value with unpriced cost and look like a loss) |
| D3 | **Total value and P&L match the table's Total row** to the cent: Total value = cash + value of the priced positions; P&L = sum of the priced positions' P&L | The cards and the Total row show the same numbers (R4: everything adds up) | Compute them separately (risk of different rounding) |
| D4 | **Return (%) = P&L ÷ Invested × 100**, rounded once, `HALF_UP`, two decimals; `null` when nothing is priced | Weighted by money invested, which is how Dana's spreadsheet computes a portfolio return | Average of the positions' returns (gives a small position the same weight as a large one) |
| D5 | **Best / worst performer by the rounded return %**; ties go to the symbol first in alphabetical order; with one priced position it is both best and worst; `null` when nothing is priced | Fixed, testable result; matches the returns shown in the table | Unrounded return (the card could disagree with the table on ties); a list of tied symbols (more complex card) |
| D6 | **Reuse `PortfolioCalculator`** (plain Java, BigDecimal, scale 2, `HALF_UP`) and the existing 60-second price cache | One place for money math; two calls within a minute use the same quotes, so the cards and the table normally agree | A second calculator (duplicated rules) |
| D7 | **Money and percent as strings** (`Money`, `Percent`), as in the portfolio design | Exact to the cent, no floating point in the browser | JSON numbers |

## 4. API contract changes (`backend/api/openapi.yaml`)

Already added to `backend/api/openapi.yaml` as part of this design (contract first). Neither implementation session changes it.

`GET /api/portfolio/summary` (tag `Portfolio`, operationId `getPortfolioSummary`), no parameters: the user comes from the session, never from the request.

- `200` with a `PortfolioSummary`.
- `401` when nobody is logged in (no body, same as `GET /api/portfolio`).

| Schema | Field | Type | Notes |
| --- | --- | --- | --- |
| `PortfolioSummary` | `totalValue` | `Money` | Cash + value of every priced position (same as `Portfolio.totals.totalValue`) |
| | `invested` | `Money` | Sum of shares × buy price of every priced position (D2) |
| | `pnl` | `Money` | Value of the priced positions − invested (same as `Portfolio.totals.totalPnl`) |
| | `returnPct` | `Percent`, nullable | pnl ÷ invested × 100 (D4); null when no position is priced |
| | `bestPerformer` | `Performer`, nullable | Highest return (D5); null when no position is priced |
| | `worstPerformer` | `Performer`, nullable | Lowest return (D5); null when no position is priced |
| | `excludedPositions` | integer | Positions left out because their price is unavailable |
| | `pricesAsOf` | string, date-time, nullable | Oldest quote time used; null when no price could be loaded |
| `Performer` | `symbol` | string | e.g. `NVDA` |
| | `returnPct` | `Percent` | That position's return, as in the table |

Example (`demo`, one price unavailable):

```json
{
  "totalValue": "98765.43",
  "invested": "89620.25",
  "pnl": "3895.18",
  "returnPct": "4.35",
  "bestPerformer": { "symbol": "NVDA", "returnPct": "38.12" },
  "worstPerformer": { "symbol": "DIS", "returnPct": "-9.40" },
  "excludedPositions": 1,
  "pricesAsOf": "2026-12-01T15:59:58Z"
}
```

## 5. Data model and migrations

None. The summary uses the existing `users`, `positions` and `cash_accounts` tables and the seed data from V2 and V4.

## 6. External services

No new service. Prices come from the existing `PriceService` (Finnhub free plan, 60-second in-memory cache, see `docs/design/portfolio.md`). Loading the page now makes two API calls (portfolio and summary), but within 60 seconds the second one is served from the cache, so the Finnhub call count stays at up to 10 a minute per user.

## 7. Back end

Package `com.computrade.lite.portfolio`; all changes inside `backend/` (except `openapi.yaml`, which is done):

- `PortfolioCalculator` gets a summary calculation on top of the existing `Result`: invested (sum of shares × buy price over priced positions), return % (D4), best and worst performer (D5). Still plain Java, no Spring, no I/O. The existing `calculate` behaviour and its tests do not change.
- `PortfolioService` gets `summaryFor(String username)`: it loads the user, cash and positions and gets the quotes exactly as `portfolioFor` does (pull the shared loading into a private method), runs the calculator, and maps the result to the generated `PortfolioSummary` (`toPlainString()` for every money and percent value, `pricesAsOf` in UTC).
- `PortfolioController` implements the new generated method `getPortfolioSummary()`: it takes the username from the `SecurityContext` and calls the service. No logic of its own.
- `SecurityConfig` needs no change: `anyRequest().authenticated()` already protects the new path and returns `401`.

## 8. Front end

All changes inside `frontend/`:

- Regenerate the typed client (`npm run generate:api`, which runs automatically before `dev`, `build` and `test`).
- A new `SummaryCards` component (`src/SummaryCards.tsx`), shown on the portfolio page above the price warning and the table.
- The portfolio page calls `GET /portfolio/summary` through `apiClient`, in parallel with `GET /portfolio`, and keeps its own loading/success/error state for the cards.
- Six cards, in this order:

| Card | Value | Colour |
| --- | --- | --- |
| Total value | `formatMoney(totalValue)` | none |
| Invested | `formatMoney(invested)` | none |
| P&L ($) | `formatMoney(pnl)` | `signClass(pnl)`: green / red |
| Return (%) | `formatPercent(returnPct)`, or "—" when null | `signClass(returnPct)` |
| Best performer | symbol and `formatPercent(returnPct)`, or "—" when null | `signClass` of its return |
| Worst performer | symbol and `formatPercent(returnPct)`, or "—" when null | `signClass` of its return |

- When `excludedPositions > 0`, a small note under the cards: "Excludes N position(s) with unavailable prices."
- Formatting only, through the existing `src/format.ts` helpers. No arithmetic in the browser.
- Card styles in `src/styles.css`, in the same look as the rest of the app; the cards wrap on narrow screens.

## 9. Security and secrets

- The endpoint takes no username or id: it always returns the logged-in investor's own numbers, so no other investor's data can be reached (US-1, R2).
- Not logged in → `401`; the front end already sends the investor to the login page on `401` (`markLoggedOut`).
- No new secrets. The Finnhub key rules from `docs/design/portfolio.md` (D7) still apply; the summary never contains or logs it.

## 10. Errors and fallbacks

| Situation | What the user sees | What the log records |
| --- | --- | --- |
| Some prices unavailable | Cards without those positions, the "Excludes N position(s)…" note | One warning per failed symbol (existing) |
| No price available at all | Total value = cash, Invested and P&L `$0.00`, Return and performers "—" | As above |
| Summary call fails, portfolio call succeeds | The table as usual; in place of the cards: "Could not load the summary." | The exception, as today |
| Summary call returns `401` | Goes to the login page | Nothing new |

## 11. Tests

- `PortfolioCalculatorTest` (unit), new cases: invested, P&L and return to the cent; return rounded half up; unavailable positions left out of invested and counted; best and worst with a tie (alphabetical); one priced position = both; nothing priced → nulls and invested `0.00`; total value and P&L equal the table totals.
- `PortfolioServiceTest` or service-level test with stubbed `PriceService` and repositories: mapping to `PortfolioSummary`, strings with two decimals, `pricesAsOf` = oldest quote.
- `PortfolioControllerTest` (web slice): `GET /api/portfolio/summary` returns the JSON shape for a logged-in user (`@WithMockUser`) and `401` when logged out; the username comes from the session.
- Front end (Vitest + Testing Library, mocked `apiClient`): six cards in order with formatted values; green/red; "—" for nulls; the excluded note; the summary error message while the table still shows.
- No test calls Finnhub or needs `FINNHUB_API_KEY`.

## 12. Standing rules

- [x] Contract first: `backend/api/openapi.yaml` changes before any code (done with this design).
- [x] The back end does all money math (BigDecimal, 2 decimals); the front end only displays.
- [x] Secrets come from environment variables only: never committed, logged, returned by the API or sent to the browser.
- [x] Tests never call outside services.
- [x] English UI and data; US dollars only.

## 13. Implementation plan

Both sessions start from `summary-cards`, where this design and the `openapi.yaml` change are committed. They run in parallel and don't depend on each other: the front end tests against a mocked client, so it doesn't need the new back end to be running. **Neither session changes `backend/api/openapi.yaml`.** If a session finds the contract wrong, it stops and raises it in section 14.

1. **Back-end session** (changes only `backend/`):
   1. Regenerate the server interface from the contract (the Gradle build does this) and check that `PortfolioApi` has `getPortfolioSummary()`.
   2. Add the summary calculation to `PortfolioCalculator`, with its unit tests first.
   3. Add `PortfolioService.summaryFor`, sharing the loading of positions, cash and quotes with `portfolioFor`.
   4. Implement `getPortfolioSummary()` in `PortfolioController`.
   5. Add the service and controller tests; run `.\gradlew.bat test` in `backend/`.
2. **Front-end session** (changes only `frontend/`):
   1. Regenerate the client (`npm run generate:api`) and check that `/api/portfolio/summary` is in `src/api/generated/schema.d.ts`.
   2. Add `SummaryCards.tsx` with the six cards, formatting, colours and null states, and its styles.
   3. Load the summary on `PortfolioPage` in parallel with the portfolio; add the summary error and `401` handling.
   4. Add the front-end tests; run `npm test`, `npm run lint` and `npm run typecheck` in `frontend/`.
3. **Check:** when both sessions are done, run both test suites, and check the page by hand with `demo` and `investor2`.

## 14. Open questions

- **Invested when a price is unavailable:** leave the position out of Invested too (D2)? 
- Answer: yes, so P&L and Return stay consistent with the table; the note under the cards says what was left out.
- **Tie between performers:** first symbol alphabetically (D5)? 
- Answer: yes; ties at two decimals are rare.
- **Cards and table out of step:** two calls could, rarely, use different quotes if the 60-second cache expires between them. 
- Answer: accept it for now; if Dana sees it, add the summary to `GET /api/portfolio` in a later design.

## 15. Review log

| Date | Who | Change |
| --- | --- | --- |
| 2026-12-01 | AI agent, with the architect | First draft from US-1 in `docs/requirements.md` and `docs/design/TEMPLATE.md`; added `GET /api/portfolio/summary` to `backend/api/openapi.yaml`. Status: In review |
| 2026-12-01 | Yuval Ishay | Approved design |
| 2026-12-01 | Yuval Ishay | Both sessions stay on `summary-cards` in the same project (no separate branches) |
