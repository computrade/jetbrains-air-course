# Computrade Lite: product requirements

Owner: Dana, product owner at Computrade.

This file says **what** the app must do and how it should look, in business terms. **How** it's built is decided in a technical design under `docs/design/`, approved by the architect before any code is written.

## Release 1: My portfolio

**A signed-in investor sees their own portfolio, valued at the latest prices.**

### R1. Log in and log out

- For now, only two demo investors can use the app: `demo` (password `demo123`) and `investor2`. No sign-up and no password reset yet.
- Investors log in with a username and a password. A wrong username or password shows "Invalid username or password", and never says which of the two was wrong.
- Passwords must be stored safely: nobody, including us, can read them.
- The home page is open to everyone. Logged out, it shows a **Log in** button; logged in, it shows the investor's name and a **Log out** button.
- Opening the portfolio page while logged out goes to the login page. After logging in, the investor goes straight to their portfolio.
- The login page looks like the rest of the app (same style as the home page).
- **Log out** ends the visit and returns to the home page.

### R2. Portfolio page

- An investor sees only their own portfolio, never another investor's.
- A table with one row per stock: Stock, Shares, Buy price, Current price, Position value, P&L ($), Return (%).
- A Cash row, and a Total row with the total value and the total P&L.
- P&L and Return are green when positive and red when negative.
- Money is shown in dollars with two decimals (for example $1,234.56); Return with two decimals and a % sign.
- The page should look like my spreadsheet (`docs/dana-spreadsheet.png`): same columns, same order.

### R3. Prices

- Current prices are the latest market prices, no more than about a minute old.
- The page shows "Prices as of <date and time>".
- We don't pay for market data in this release: the price source must be free.
- If a price can't be loaded, that stock shows "Price unavailable" and is left out of the totals, with a short message on the page. The page still opens.

### R4. Demo data

- Two demo investors with made-up holdings in real US-listed stocks (for example Apple and Microsoft): 10 stocks and some cash for `demo`, a few stocks and some cash for `investor2`.
- At least two of demo's stocks are at a loss, so losses show in red (agreed with Dana).
- The numbers must always add up, to the cent: position value, P&L, return and the totals.

### R5. Language and currency

- Everything on screen is in English.
- All money is in US dollars, everywhere.

### Out of scope for Release 1

Registration, password reset, buying and selling, charts, deposits.


## US-1 Summary cards

Dana: "I don't want to add up the rows myself. I want to see at a glance how my whole portfolio is doing."

- Six cards above the portfolio table: Total value, Invested, P&L ($), Return (%), Best performer, Worst performer.
- Total value = the positions' value plus cash. Invested = the sum of shares × buy price.
- Best and worst performer by return (%), with the symbol and the %.
- A stock with "Price unavailable" is left out of the totals, as in the table.
- All money math in the back end; the browser only shows it. US dollars, green for gains, red for losses.
- Each investor sees only their own numbers.