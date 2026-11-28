# Design: <feature name>

**Status:** Draft  <!-- Draft → In review → Approved -->
**Approved by:** <architect>, <date>  <!-- filled in only at approval -->
**Requirements:** <links to the sections of docs/requirements.md this design covers, e.g. R2, R3>
**Branch:** <start branch> → <end branch>

## 1. Summary

Two or three sentences: what this design delivers and the main technical choice.

## 2. Scope

- **In:** <what this design covers>
- **Out:** <what it leaves for later, and where that goes>

## 3. Decisions

One row per decision the architect must approve.

| # | Decision | Why | Alternatives considered |
| --- | --- | --- | --- |
| D1 | | | |

## 4. API contract changes (`backend/api/openapi.yaml`)

Endpoints added or changed, with request and response shapes. The contract changes first; both sides are regenerated from it.

## 5. Data model and migrations

Tables, columns and Flyway migrations, including seed data.

## 6. External services

Each outside service: what it's used for, its limits (rate, plan), how it's called, and what happens when it fails.

## 7. Back end

Components and their responsibilities. No code, only structure and rules.

## 8. Front end

Pages and components, the data each one shows, and where it comes from.

## 9. Security and secrets

Who can see what; how keys and passwords are stored and passed; what must never be logged, returned or committed.

## 10. Errors and fallbacks

What the user sees when something fails, and what the logs record.

## 11. Tests

What is tested at each level, and what is stubbed. Tests never call outside services.

## 12. Standing rules

Every design confirms these, or says why it can't:

- [ ] Contract first: `backend/api/openapi.yaml` changes before any code.
- [ ] The back end does all money math (BigDecimal, 2 decimals); the front end only displays.
- [ ] Secrets come from environment variables only: never committed, logged, returned by the API or sent to the browser.
- [ ] Tests never call outside services.
- [ ] English UI and data; US dollars only.

## 13. Implementation plan

Ordered steps, split by session, each one small enough to review:

1. **Back-end session:** <steps>
2. **Front-end session:** <steps>

## 14. Open questions

Questions for the architect or the product owner, each with a suggested answer.

## 15. Review log

| Date | Who | Change |
| --- | --- | --- |
| | | |
