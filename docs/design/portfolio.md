# Design: Portfolio (R2 + R3)

**Status:** Approved  
**Approved by:** Yuval Ishay 28-11-2026
**Requirements:** [R2 Portfolio page, R3 Prices, R4 Demo data, R5 Language and currency](../requirements.md). R1 (login) is a separate design.
**Branch:** `v1-home` → `portfolio-api` (back end) → `portfolio-page` (front end)

## 1. Summary

A new endpoint, `GET /api/portfolio`, returns the demo investor's positions, cash and totals, priced with the latest quotes from Finnhub's free plan. The back end does every calculation; the front end shows a table that looks like Dana's spreadsheet. Until login exists, the endpoint always returns the fixed demo user `demo`.

## 2. Scope

- **In:** the portfolio contract, the database tables and demo data, live prices with a 60-second cache, the fallback when a price can't be loaded, the portfolio page.
- **Out:** login and per-user access (R1, its own design); summary cards, daily change and % of portfolio (later user stories); company names (only the symbol is shown, see D4).

## 3. Decisions

| # | Decision | Why | Alternatives considered |
| --- | --- | --- | --- |
| D1 | Prices from the **Finnhub free plan**, quote endpoint (`GET /api/v1/quote?symbol=<SYMBOL>`, fields `c` and `t`) | Free (R3), covers US-listed stocks (R4, R5), returns the latest price and its time in one call | Alpha Vantage free plan (25 calls a day: too few); scraping a website (fragile, against terms) |
| D2 | **Cache each quote for 60 seconds**, in memory, per symbol | R3 allows prices up to about a minute old; the free plan allows 60 calls a minute, and one page load needs up to 10 | No cache (one page refresh a few times a minute would hit the limit); a shared cache such as Redis (not needed for one instance) |
| D3 | **Money travels as strings** with exactly two decimals (`"1234.56"`); return % the same (`"12.34"`) | R4: exact to the cent. Strings keep BigDecimal values exact; JSON numbers become floating point in the browser | JSON numbers (rounding errors in JavaScript); integer cents (harder to read in Swagger and in reviews) |
| D4 | **Show the symbol only** (AAPL), no company name | Dana's spreadsheet shows symbols; a name needs another Finnhub call per stock | Finnhub company profile (doubles the calls); a names column in the database (more seed data to maintain) |
| D5 | **"Prices as of" = the oldest quote time** used on the page | The page never claims a price is newer than it is | The newest quote time (misleading when one quote is stale); the request time (not the market's time) |
| D6 | **Fixed demo user** `demo`, read from the property `portfolio.demo-username` | Login comes in R1; the property makes the later change one place | Hard-coded username in the service (easy to forget when login arrives) |
| D7 | Finnhub key only in the **`FINNHUB_API_KEY` environment variable**, sent in the `X-Finnhub-Token` header | Each developer has their own free key; a header keeps it out of URLs and access logs | Key in `application.yml` or a `.env` file in the repo (would be committed); `token` query parameter (ends up in logs) |

## 4. API contract changes (`backend/api/openapi.yaml`)

Add one endpoint and its schemas. The contract changes first; the server interface and the front-end client are regenerated from it.

`GET /api/portfolio` (tag `Portfolio`, operationId `getPortfolio`) → `200` with a `Portfolio`:

| Schema | Field | Type | Notes |
| --- | --- | --- | --- |
| `Portfolio` | `owner` | string | Username, `demo` for now |
| | `positions` | array of `Position` | Sorted by symbol |
| | `cash` | `Money` | |
| | `totals` | `PortfolioTotals` | |
| | `pricesAsOf` | string, date-time, nullable | Oldest quote time used (D5); null when no price could be loaded |
| | `priceWarning` | string, nullable | Short message when one or more prices are unavailable, e.g. "2 prices are unavailable and are left out of the totals." |
| `Position` | `symbol` | string | e.g. `AAPL` |
| | `shares` | integer | |
| | `buyPrice` | `Money` | Price per share when bought |
| | `currentPrice` | `Money`, nullable | Null when the price is unavailable |
| | `positionValue` | `Money`, nullable | shares × current price |
| | `pnl` | `Money`, nullable | position value − shares × buy price |
| | `returnPct` | `Percent`, nullable | pnl ÷ (shares × buy price) × 100 |
| | `priceStatus` | enum `OK`, `UNAVAILABLE` | |
| `PortfolioTotals` | `totalValue` | `Money` | Cash + the value of every priced position |
| | `totalPnl` | `Money` | Sum of the P&L of every priced position |
| | `excludedPositions` | integer | Positions left out because their price is unavailable |
| `Money` | | string, pattern `^-?\d+\.\d{2}$` | US dollars, two decimals (D3) |
| `Percent` | | string, pattern `^-?\d+\.\d{2}$` | Two decimals, no % sign |

No error body is needed for R2/R3: a missing price is a normal `200` with `priceStatus: UNAVAILABLE`.

## 5. Data model and migrations

New migration `backend/src/main/resources/db/migration/V2__portfolio.sql`:

| Table | Columns | Notes |
| --- | --- | --- |
| `users` | `id` bigserial PK, `username` varchar(50) unique not null, `display_name` varchar(100) not null | R1 adds a password column in its own migration |
| `positions` | `id` bigserial PK, `user_id` FK → users not null, `symbol` varchar(10) not null, `shares` integer not null check > 0, `buy_price` numeric(14,2) not null check > 0 | Unique (`user_id`, `symbol`) |
| `cash_accounts` | `user_id` PK, FK → users, `balance` numeric(14,2) not null check >= 0 | One row per user |

Seed data, in the same migration (fictional holdings, real US symbols, US dollars). Each position cost about $10,000 when bought:

| User | Symbol | Shares | Buy price ($) | Cost ($) |
| --- | --- | --- | --- | --- |
| `demo` (Demo Investor) | AAPL | 58 | 172.40 | 9,999.20 |
|  | MSFT | 27 | 368.10 | 9,938.70 |
|  | NVDA | 84 | 118.75 | 9,975.00 |
|  | AMZN | 56 | 178.30 | 9,984.80 |
|  | GOOGL | 66 | 151.20 | 9,979.20 |
|  | META | 20 | 492.60 | 9,852.00 |
|  | JPM | 51 | 196.45 | 10,018.95 |
|  | V | 36 | 274.80 | 9,892.80 |
|  | KO | 163 | 61.35 | 10,000.05 |
|  | DIS | 95 | 104.90 | 9,965.50 |
| `investor2` (Second Investor) | AAPL | 53 | 189.00 | 10,017.00 |
|  | KO | 158 | 63.10 | 9,969.80 |
|  | TSLA | 41 | 245.50 | 10,065.50 |

Cash: `demo` $5,250.00; `investor2` $2,000.00.

## 6. External services

**Finnhub quote API, free plan (D1).**

- Call: `GET https://finnhub.io/api/v1/quote?symbol=<SYMBOL>` with header `X-Finnhub-Token: <key>`. Use field `c` (current price) and `t` (Unix time of the price). Outside market hours `c` is the last trade price.
- Limits: 60 calls a minute on the free plan; answered by the 60-second cache (D2).
- A quote with `c = 0` and `t = 0` means an unknown symbol: treat it as unavailable.
- Timeouts: 2 s to connect, 3 s to read.
- Failure (no key, timeout, HTTP error, 429, unknown symbol): that symbol's price is unavailable. Failures are not cached, so the next page load tries again.

## 7. Back end

Package `com.computrade.lite`:

- `portfolio.PortfolioController` implements the generated `PortfolioApi`; no logic of its own.
- `portfolio.PortfolioService` loads the demo user's positions and cash, asks the price service for each symbol, and passes everything to the calculator.
- `portfolio.PortfolioCalculator` is plain Java with no Spring or I/O: all money math with BigDecimal, scale 2, `RoundingMode.HALF_UP`, applied once at each displayed value. Unavailable positions are left out of the totals and counted in `excludedPositions`.
- `portfolio.*Entity` and `*Repository` for the three tables (Spring Data JPA; `ddl-auto: validate` stays).
- `prices.PriceService` interface: `Optional<Quote> latest(String symbol)`, where `Quote` holds the price (BigDecimal) and its time (Instant).
- `prices.FinnhubPriceService` implements it with Spring's `RestClient` and the in-memory cache (D2). No new dependencies.
- `prices.FinnhubProperties` (`@ConfigurationProperties("finnhub")`): `base-url` (default `https://finnhub.io/api/v1`), `api-key`, `cache-ttl` (default 60 s).

`application.yml` additions:

```yaml
finnhub:
  api-key: ${FINNHUB_API_KEY:}
  base-url: https://finnhub.io/api/v1
  cache-ttl: 60s

portfolio:
  demo-username: demo
```

## 8. Front end

- Regenerate the typed client from the contract (`npm run generate:api`) and call `GET /api/portfolio` through `src/api/client.ts`.
- A **My portfolio** page, linked from the home page, with a table in Dana's column order: Stock, Shares, Buy price, Current price, Position value, P&L ($), Return (%); then a Cash row and a Total row.
- Formatting only: add `$` and thousands separators to `Money` strings, `%` to `Percent`. No arithmetic in the browser.
- P&L and Return green when positive, red when negative (by the sign of the string).
- "Price unavailable" in the Current price cell of an unavailable position, empty value cells, and `priceWarning` shown above the table.
- "Prices as of <date and time>" under the table, from `pricesAsOf`, in the browser's local time.

## 9. Security and secrets

- Until R1, `GET /api/portfolio` is public and only ever returns the demo user. No other user's data can be reached, because the username isn't a parameter.
- The Finnhub key (D7): read only from `FINNHUB_API_KEY` through `finnhub.api-key` with an empty default, so the app starts without it. Sent only in the `X-Finnhub-Token` header. Never logged (not even in error messages), never returned by the API, never sent to the browser, never in a committed file, test or example.
- When the key is empty, log one warning at startup: "FINNHUB_API_KEY is not set: prices will show as unavailable". The warning never contains a key value.
- The root `README.md` gets a short "Finnhub API key" section: get a free key at finnhub.io, set `FINNHUB_API_KEY` on Windows, macOS or Linux, restart the IDE.

## 10. Errors and fallbacks

| Situation | What the user sees | What the log records |
| --- | --- | --- |
| No key set | Every price "Price unavailable", the warning message, totals with cash only | One startup warning |
| Finnhub timeout, error or 429 for a symbol | That stock "Price unavailable", the warning message, totals without it | One warning per failed symbol, without the key or the full URL |
| Unknown symbol (`c = 0`, `t = 0`) | Same as above | Same as above |
| Database down | The page's standard error | The exception, as today |

## 11. Tests

- `PortfolioCalculatorTest` (unit): position value, P&L, return and totals to the cent; rounding half up; an unavailable position left out and counted; cash only when every price is missing.
- `FinnhubPriceServiceTest`: `MockRestServiceServer` stubs Finnhub. Checks the `X-Finnhub-Token` header is sent and the key isn't in the URL; `c = 0`, `t = 0` treated as unavailable; a second call within 60 s uses the cache; errors return empty.
- `PortfolioControllerTest` (web slice): a stubbed `PortfolioService`; checks the JSON shape and that money fields are two-decimal strings.
- Front end: Vitest + Testing Library with a mocked client; column order, green/red, "Price unavailable" and the warning.
- No test calls Finnhub or needs `FINNHUB_API_KEY`.

## 12. Standing rules

- [x] Contract first: `backend/api/openapi.yaml` changes before any code.
- [x] The back end does all money math (BigDecimal, 2 decimals); the front end only displays.
- [x] Secrets come from environment variables only: never committed, logged, returned by the API or sent to the browser.
- [x] Tests never call outside services.
- [x] English UI and data; US dollars only.

## 13. Implementation plan

1. **Back-end session** (`v1-home` → `portfolio-api`):
   1. Add `GET /api/portfolio` and its schemas to `backend/api/openapi.yaml`; regenerate.
   2. Add `V2__portfolio.sql` with the three tables and the seed data.
   3. Add the entities and repositories.
   4. Add `FinnhubProperties`, `PriceService` and `FinnhubPriceService` with the cache and the startup warning; add the `application.yml` keys.
   5. Add `PortfolioCalculator`, `PortfolioService` and `PortfolioController`.
   6. Add the back-end tests; run `./gradlew test` in `backend/` (the Gradle wrapper lives there, not in the repo root).
   7. Add the "Finnhub API key" section to the root `README.md`.
2. **Front-end session** (`portfolio-api` → `portfolio-page`):
   1. Regenerate the client.
   2. Add the My portfolio page and the link from the home page.
   3. Add the table, formatting, colours and the unavailable states.
   4. Add the front-end tests; run `npm test` in `frontend/`.

## 14. Open questions

- **Front-end routing:** the app has no router yet. Suggested answer: add React Router with an exact version, one route `/portfolio`. answer: Answered: add React Router with an exact version, one route `/portfolio`.

## 15. Review log

| Date | Who | Change |
| --- | --- | --- |
| 2026-11-28 | AI agent, with the architect | First draft from `docs/requirements.md` and `docs/design/TEMPLATE.md` |
| 2026-11-28 | Yuval Ishay | Review and approved. |
| 2026-11-29 | Yuval Ishay | React Router with an exact version. |
| 2026-12-02 | AI agent | BUG-1: `CashAccountRepository.findBalanceByUsername` joined `users` without linking `cash_accounts.user_id`, so every user got demo's cash. Query fixed; added `CashAccountRepositoryTest` (Testcontainers, `pgvector/pgvector:pg17`, Flyway demo data): investor2 $2,000.00, demo $5,250.00. |