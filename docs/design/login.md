# Design: Login (R1)

**Status:** Approved
**Approved by:** Yuval Ishay, 2026-11-30
**Requirements:** [R1 Log in and log out](../requirements.md), and the first rule of [R2](../requirements.md): an investor sees only their own portfolio, never another investor's.
**Branch:** `portfolio-page` → `login` (back-end session, then front-end session)

## 1. Summary

Investors log in with a username and a password, and `GET /api/portfolio` returns the portfolio of whoever is logged in, instead of the fixed demo user. The main choice: a simple Spring Security session login through three JSON endpoints (`/api/auth/login`, `/api/auth/me`, `/api/auth/logout`), with an HTTP-only session cookie, BCrypt password hashes and CSRF protection. The front end gets a login page, Log in and Log out on the home page, and a redirect to the login page when the portfolio is opened logged out.

## 2. Scope

- **In:** the three auth endpoints in the contract; a password column and the two demo investors' hashes; the Spring Security setup; the portfolio for the logged-in investor; the login page, the home page's Log in / Log out, and the redirect back to the portfolio after login.
- **Out:** registration and password reset (out of scope for Release 1); the 30-minute inactivity timeout and its "Your session has expired" message (a later user story); account lockout and login rate limiting; "remember me"; HTTPS (local development only).

## 3. Decisions

| # | Decision | Why | Alternatives considered |
| --- | --- | --- | --- |
| D1 | **Session login with Spring Security**: the server keeps the login in an HTTP session; the browser holds only the session cookie (`JSESSIONID`, `HttpOnly`, `SameSite=Lax`) | Simple, standard and easy to review. JavaScript can't read the cookie, and logout really ends the session on the server | JWT in local storage (readable by any script on the page; logout can't revoke it); HTTP Basic (browser pop-up, password sent on every request); an identity server such as Keycloak (far more than two demo users need) |
| D2 | **Three JSON endpoints** in the contract: `POST /api/auth/login`, `GET /api/auth/me`, `POST /api/auth/logout`, implemented by an `AuthController` | Contract first: the front end calls them through the typed client like any other endpoint, and they show in Swagger | Spring's built-in form login (HTML redirects and a form post, not in the contract and awkward for a React app) |
| D3 | **CSRF protection for a single-page app**: Spring Security's cookie token repository. The `XSRF-TOKEN` cookie is readable by the page, and the front end sends its value in the `X-XSRF-TOKEN` header on every `POST`, `PUT`, `PATCH` and `DELETE`, the login itself included | With a session cookie, another website could otherwise send requests in the investor's name. This is the setup Spring Security documents for single-page apps (`csrf.spa()`) | Disabling CSRF (unsafe with cookie sessions); relying on `SameSite` alone (not every browser and case is covered) |
| D4 | **Passwords stored as BCrypt hashes** in a new `password_hash` column; Spring Security's `BCryptPasswordEncoder` | R1: "nobody, including us, can read them". BCrypt is slow on purpose and salted | Plain or reversible storage (fails R1); SHA-256 (fast, so easy to brute-force) |
| D5 | **Users come from the database** through a `UserDetailsService` over the existing `users` table | One source of truth: the same rows the portfolio already uses | In-memory users in `application.yml` (passwords in a config file, two lists of users to keep in sync) |
| D6 | **The portfolio is always the logged-in investor's**: the username comes from the security context, never from the request. The property `portfolio.demo-username` and the fixed-user method are removed | R2: never another investor's portfolio. With no username parameter, there's nothing to tamper with | A `?username=` or `/api/portfolio/{username}` parameter checked against the login (one missed check exposes everyone) |
| D7 | **API calls without a login get `401`** with no body and no redirect; the front end decides where to go | A JSON API shouldn't answer with an HTML login page or a browser pop-up | Spring's default redirect to `/login` (breaks the typed client); `403` (means "logged in but not allowed") |
| D8 | **One answer for every failed login**: `401` with `{ "message": "Invalid username or password" }`, whether the username or the password was wrong | R1: never say which of the two was wrong | Separate messages (tells an attacker which usernames exist) |
| D9 | **Front-end auth state from `GET /api/auth/me`**, loaded once when the app starts and kept in a small auth context; a route guard sends a logged-out visitor from `/portfolio` to `/login?next=/portfolio` | The page never guesses: the server says who is logged in. `next` brings the investor back to where they were going (R1) | Storing "logged in" in local storage (can disagree with the server); a full page reload after login (loses where they were going) |

## 4. API contract changes (`backend/api/openapi.yaml`)

Add three endpoints (tag `Auth`) and three schemas, and add a `401` response to `GET /api/portfolio`. The contract changes first; the server interfaces and the front-end client are regenerated from it.

| Endpoint | operationId | Request | Responses |
| --- | --- | --- | --- |
| `POST /api/auth/login` | `login` | `LoginRequest` | `200` `CurrentUser`; `401` `ErrorMessage` ("Invalid username or password"); `403` when the CSRF token is missing |
| `GET /api/auth/me` | `getCurrentUser` | — | `200` `CurrentUser`; `401` when nobody is logged in |
| `POST /api/auth/logout` | `logout` | — | `204`; also `204` when nobody was logged in |
| `GET /api/portfolio` (changed) | `getPortfolio` | — | `200` `Portfolio` of the logged-in investor; **`401`** when nobody is logged in. Summary becomes "The logged-in investor's portfolio valued at the latest prices." |

| Schema | Field | Type | Notes |
| --- | --- | --- | --- |
| `LoginRequest` | `username` | string, required, 1–50 characters | |
| | `password` | string, required, 1–100 characters, `format: password` | Never logged or returned |
| `CurrentUser` | `username` | string | e.g. `demo` |
| | `displayName` | string | e.g. `Demo Investor`; shown on the home page |
| `ErrorMessage` | `message` | string | A sentence safe to show the user |

## 5. Data model and migrations

New migration `backend/src/main/resources/db/migration/V3__login.sql`:

| Table | Change | Notes |
| --- | --- | --- |
| `users` | Add `password_hash` varchar(100), filled for both demo investors, then `NOT NULL` | BCrypt hashes only (they start with `$2a$` or `$2b$`); never a plain password |

Seed passwords (demo only, from R1 and section 14):

| User | Password | Stored as |
| --- | --- | --- |
| `demo` | `demo123` (R1) | BCrypt hash, strength 10 |
| `investor2` | see section 14 | BCrypt hash, strength 10 |

The hashes are generated once with `BCryptPasswordEncoder` (for example from a throwaway test that prints them, deleted afterwards) and pasted into the migration. The existing users, positions and cash stay as they are; `V2__portfolio.sql` is not edited.

## 6. External services

None added. The Finnhub price service is unchanged.

## 7. Back end

New dependency: `spring-boot-starter-security`, and Spring Security's test support for the tests.

New package `com.computrade.lite.auth`:

- `auth.SecurityConfig` (one `SecurityFilterChain`):
  - Public: `GET /api/ping`, `POST /api/auth/login`, `GET /api/auth/me`, `POST /api/auth/logout`, `/actuator/health`, `/actuator/info`, Swagger UI (`/swagger-ui/**`, `/swagger-ui.html`) and the contract it shows (`/api-docs/**`, `/v3/api-docs/**`).
  - Everything else needs a logged-in user, including `/api/portfolio`.
  - CSRF on, with the single-page-app setup (D3).
  - Error dispatches are public (`dispatcherTypeMatchers(DispatcherType.ERROR)`), so a request rejected by CSRF shows its real status (`403`) instead of an empty `401` from Spring's `/error` page.
  - Swagger UI sends the CSRF token too: `springdoc.swagger-ui.csrf.enabled: true` in `application.yml`, so it reads the `XSRF-TOKEN` cookie and sends `X-XSRF-TOKEN`; call `GET /api/auth/me` first to get the cookie. CSRF stays on for the login (D3 unchanged).
  - Unauthenticated requests answer `401` (D7); no form login, no HTTP Basic, no default login page.
  - Session fixation protection on (the default): a new session ID after login.
  - A `BCryptPasswordEncoder` bean and an `AuthenticationManager` built from the user details service.
- `auth.DatabaseUserDetailsService` loads a user by username from `UserRepository` and returns their username, password hash and no extra roles. An unknown username throws the usual `UsernameNotFoundException`, which Spring Security turns into the same failure as a wrong password.
- `auth.AuthController` implements the generated `AuthApi`:
  - `login`: authenticates through the `AuthenticationManager`; on success saves the security context in the HTTP session explicitly (a custom login endpoint must do this itself) and returns `CurrentUser`; on any failure returns `401` with the message from D8.
  - `getCurrentUser`: the logged-in user as `CurrentUser`, or `401`.
  - `logout`: clears the security context, invalidates the session and expires the session cookie; `204`.
- `portfolio.UserEntity` gets the `passwordHash` field (column `password_hash`). It is never mapped to an API model.
- `portfolio.PortfolioService`: `demoPortfolio()` becomes `portfolioFor(String username)`; the `portfolio.demo-username` property is removed from the service and from `application.yml`.
- `portfolio.PortfolioController` passes the authenticated username (from the security context) to the service. No other change.

## 8. Front end

- Regenerate the typed client (`npm run generate:api`).
- `src/api/client.ts`: a client middleware that reads the `XSRF-TOKEN` cookie and sends it as the `X-XSRF-TOKEN` header on `POST`, `PUT`, `PATCH` and `DELETE` (D3). Requests stay same-origin through the Vite proxy, so the browser sends the cookies by itself.
- An auth context (`src/auth/`) that calls `GET /auth/me` when the app starts and holds one of: loading, logged out, or logged in with `CurrentUser`. It offers `login(username, password)` and `logout()`.
- A **login page** at `/login`: Username, Password (a password field), and a **Log in** button. A `401` shows "Invalid username or password" and clears the password field. After a successful login it goes to `next` if that is a path inside the app (it must start with a single `/`), otherwise to the portfolio page. It uses the app's existing styles, like the home page.
- A route guard around `/portfolio`: while loading it shows nothing; logged out, it goes to `/login?next=/portfolio`.
- The **home page**: logged out, a **Log in** button that opens `/login`; logged in, the investor's display name and a **Log out** button. Log out calls `POST /auth/logout` and returns to the home page, logged out. The My portfolio link stays.
- The portfolio page: a `401` (for example after the server restarts) is treated as logged out and goes to the login page.
- No password, token or session ID is ever written to local storage, session storage, the console or the URL.

## 9. Security and secrets

- Passwords are stored only as BCrypt hashes. The plain password exists only in the login request; it is never logged, never returned, never stored in the browser.
- One answer for every failed login (D8). The logs record a failed login with the username only, never the password.
- The session cookie is `HttpOnly` and `SameSite=Lax`. `Secure` is off because local development runs on plain HTTP; a real deployment would switch it on.
- CSRF is on for every state-changing request, the login included (D3).
- The portfolio's owner comes only from the session (D6). No endpoint takes a username for reading data.
- Who can see what: logged out, only the home page (served by the front end) and the public back-end paths: the `Backend: ok` check (`/api/ping`), login, `me`, logout, the health check and Swagger UI with the contract (section 7). Everything else, the portfolio included, needs a logged-in investor, who sees only their own portfolio.
- The demo passwords appear in `docs/requirements.md` and this design on purpose: they are demo accounts with made-up data. Real passwords never go into the repo.
- The Finnhub key rules from the portfolio design are unchanged.

## 10. Errors and fallbacks

| Situation | What the user sees | What the log records |
| --- | --- | --- |
| Wrong username or password | "Invalid username or password" on the login page | One line: failed login for the username, no password |
| Portfolio opened while logged out | The login page, then the portfolio after login | Nothing |
| Session gone (server restarted) | The next portfolio load goes to the login page | Nothing |
| CSRF token missing or wrong | The action fails; the login page shows a general "Something went wrong, please try again" | Spring Security's standard `403` debug line |
| Database down during login | The general error message on the login page | The exception, as today |

## 11. Tests

- `AuthControllerTest` (web slice with the security configuration): a correct login returns `200` and the user; a wrong password and an unknown username both return `401` with the same message; `GET /api/auth/me` returns `401` logged out and the user logged in; logout returns `204`, after which `me` is `401`; a login without the CSRF token returns `403`.
- `PortfolioControllerTest` (updated): logged out, `401`; logged in as a test user, the service is called with that username.
- `DatabaseUserDetailsServiceTest` (unit, mocked repository): a known user comes back with their hash; an unknown username throws `UsernameNotFoundException`.
- Front end (Vitest + Testing Library, mocked client): the login page shows "Invalid username or password" on `401`; a successful login goes to `next`; an outside `next` (for example `//evil.com`) or no `next` goes to the portfolio page; the route guard sends a logged-out visitor to `/login?next=/portfolio`; the home page shows Log in logged out and the name and Log out logged in; the client middleware adds `X-XSRF-TOKEN` to a `POST` and not to a `GET`.
- No test calls Finnhub or needs `FINNHUB_API_KEY`; no test needs the real database.

## 12. Standing rules

- [x] Contract first: `backend/api/openapi.yaml` changes before any code.
- [x] The back end does all money math (BigDecimal, 2 decimals); the front end only displays. (No money changes here.)
- [x] Secrets come from environment variables only: never committed, logged, returned by the API or sent to the browser. (The demo passwords are not secrets; see section 9.)
- [x] Tests never call outside services.
- [x] English UI and data; US dollars only.

## 13. Implementation plan

1. **Back-end session** (on `portfolio-page`):
   1. Add the three auth endpoints, the three schemas and the `401` on `GET /api/portfolio` to `backend/api/openapi.yaml`; regenerate.
   2. Add `spring-boot-starter-security` and the security test support to `backend/build.gradle`.
   3. Add `V3__login.sql` with the `password_hash` column and the two BCrypt hashes.
   4. Add `passwordHash` to `UserEntity`; add `DatabaseUserDetailsService` and `SecurityConfig`.
   5. Add `AuthController`.
   6. Change `PortfolioService` and `PortfolioController` to use the logged-in username; remove `portfolio.demo-username`.
   7. Add and update the back-end tests; run `./gradlew test` in `backend/` (the Gradle wrapper lives there, not in the repo root).
2. **Front-end session** (after the back-end session):
   1. Regenerate the client; add the CSRF middleware to `src/api/client.ts`.
   2. Add the auth context and the login page at `/login`.
   3. Add the route guard around `/portfolio`, and the `401` handling on the portfolio page.
   4. Add Log in, the display name and Log out to the home page.
   5. Add the front-end tests; run `npm test` in `frontend/`.

## 14. Open questions

- **`investor2`'s password:** R1 gives `demo` / `demo123` but no password for `investor2`. 
- Answer: `investor123`, with the same rules as `demo`'s (demo only, stored as a BCrypt hash).
  

## 15. Review log

| Date | Who | Change |
| --- | --- | --- |
| 2026-11-30 | AI agent, with the architect | First draft from `docs/requirements.md` and `docs/design/TEMPLATE.md` |
| 2026-11-30 | Yuval Ishay | Approved design |
| 2026-11-30 | Yuval Ishay | Found in Swagger during the back-end session: error dispatches public, and Swagger UI sends the CSRF token through springdoc. D3 unchanged. |
| 2026-11-30 | Yuval Ishay | Found while testing the front end, agreed with Dana (R1 updated): after login, go to the portfolio page by default; the login page uses the app's existing styles. |
