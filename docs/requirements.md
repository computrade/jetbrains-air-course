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

## US-2 Daily change

Dana: "The table tells me how I'm doing since I bought. I also want to see how each stock moved today."

- A new column in the portfolio table, Daily change, after Return (%).
- For each stock: how much its value moved since the previous close, in dollars and in percent, for example $120.50 (1.23%).
- Today's move is the current price compared with the previous close from our price source.
- The Total row shows the whole portfolio's move today, in dollars.
- Green when up, red when down. A stock with "Price unavailable" shows nothing and is left out of the total.
- All money math in the back end; the browser only shows it. US dollars.

## US-3 % of portfolio

Dana: "I want to know how much of my money sits in each stock, so I can see if I'm putting too much in one place."

- A new column in the portfolio table, % of portfolio, after Return (%).
- For each stock: its position value as a percentage of the total value (positions plus cash).
- The Cash row shows cash as a percentage too. The Total row shows 100.00%.
- A stock with "Price unavailable" shows nothing and is left out, as in the totals.
- All math in the back end; the browser only shows it.

## BUG-1 investor2 sees the wrong cash

Dana: "I logged in as investor2 and the Cash row says $5,250.00. That's demo's cash. investor2 has $2,000.00."

- **Steps:** log in as `investor2` and open the portfolio page.
- **Expected:** Cash $2,000.00, investor2's own cash.
- **Actual:** Cash $5,250.00, which is demo's cash. The total value, % of portfolio and the summary cards are wrong by the same amount.
- Each investor sees only their own cash, everywhere. demo's Cash stays $5,250.00.
- A test must catch this if it ever comes back.

## US-4 Charts

Dana: "Give me the charts I have in my spreadsheet. The table has the details, but I want to see the shape of my portfolio at a glance."

- Three charts on the portfolio page, as in my spreadsheet (`docs/dana-charts.png`):
  - **Position value:** a bar chart with one bar per stock and one for Cash, largest first.
  - **Portfolio share:** a pie chart with one slice per stock and one for Cash, with the same % as the % of portfolio column.
  - **Return (%):** a horizontal bar chart with one bar per stock around zero, best first: gains in green to the right, losses in red to the left.
- Pointing at a bar or a slice shows the stock and its value: dollars with two decimals, or a % with two decimals.
- The charts show the same numbers as the table. A stock with "Price unavailable" is left out of the charts, with a short note.
- All math in the back end; the browser only draws. US dollars, English.
