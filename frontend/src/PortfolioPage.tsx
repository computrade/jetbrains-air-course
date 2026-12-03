import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { apiClient } from './api/client';
import { useAuth } from './auth/AuthContext';
import type { components } from './api/generated/schema';
import {
  formatMoney,
  formatMoneyAndPercent,
  formatPercent,
  signClass,
} from './format';
import PortfolioCharts from './PortfolioCharts';
import SummaryCards from './SummaryCards';

type Portfolio = components['schemas']['Portfolio'];
type PortfolioSummary = components['schemas']['PortfolioSummary'];

type PortfolioState =
  | { kind: 'loading' }
  | { kind: 'success'; portfolio: Portfolio }
  | { kind: 'error' };

type SummaryState =
  | { kind: 'loading' }
  | { kind: 'success'; summary: PortfolioSummary }
  | { kind: 'error' };

function PortfolioPage() {
  const [state, setState] = useState<PortfolioState>({ kind: 'loading' });
  const [summaryState, setSummaryState] = useState<SummaryState>({
    kind: 'loading',
  });
  const { markLoggedOut } = useAuth();

  useEffect(() => {
    let active = true;

    void apiClient
      .GET('/portfolio')
      .then(({ data, error, response }) => {
        if (!active) {
          return;
        }

        if (response.status === 401) {
          markLoggedOut();
          return;
        }

        if (error || !data) {
          setState({ kind: 'error' });
          return;
        }

        setState({ kind: 'success', portfolio: data });
      })
      .catch(() => {
        if (active) {
          setState({ kind: 'error' });
        }
      });

    void apiClient
      .GET('/portfolio/summary')
      .then(({ data, error, response }) => {
        if (!active) {
          return;
        }

        if (response.status === 401) {
          markLoggedOut();
          return;
        }

        if (error || !data) {
          setSummaryState({ kind: 'error' });
          return;
        }

        setSummaryState({ kind: 'success', summary: data });
      })
      .catch(() => {
        if (active) {
          setSummaryState({ kind: 'error' });
        }
      });

    return () => {
      active = false;
    };
  }, [markLoggedOut]);

  return (
    <main className="portfolio-page">
      <p>
        <Link to="/">← Home</Link>
      </p>
      <h1>My portfolio</h1>
      {state.kind === 'loading' && <p role="status">Loading your portfolio…</p>}
      {state.kind === 'error' && (
        <p role="alert">
          Could not load your portfolio. Make sure the back end is running and
          try again.
        </p>
      )}
      {state.kind === 'success' && summaryState.kind === 'success' && (
        <SummaryCards summary={summaryState.summary} />
      )}
      {state.kind === 'success' && summaryState.kind === 'error' && (
        <p role="alert">Could not load the summary.</p>
      )}
      {state.kind === 'success' && (
        <PortfolioCharts portfolio={state.portfolio} />
      )}
      {state.kind === 'success' && (
        <PortfolioTable portfolio={state.portfolio} />
      )}
    </main>
  );
}

function PortfolioTable({ portfolio }: { portfolio: Portfolio }) {
  const { positions, cash, totals, pricesAsOf, priceWarning } = portfolio;

  return (
    <>
      {priceWarning && (
        <p className="price-warning" role="alert">
          {priceWarning}
        </p>
      )}
      <table className="portfolio-table">
        <thead>
          <tr>
            <th scope="col" className="text">
              Stock
            </th>
            <th scope="col">Shares</th>
            <th scope="col">Buy price</th>
            <th scope="col">Current price</th>
            <th scope="col">Position value</th>
            <th scope="col">P&amp;L ($)</th>
            <th scope="col">Return (%)</th>
            <th scope="col" className="daily-change">
              Daily change
            </th>
            <th scope="col">% of portfolio</th>
          </tr>
        </thead>
        <tbody>
          {positions.map((position) => {
            const unavailable =
              position.priceStatus === 'UNAVAILABLE' ||
              position.currentPrice == null;
            return (
              <tr key={position.symbol}>
                <th scope="row" className="text">
                  {position.symbol}
                </th>
                <td>{position.shares}</td>
                <td>{formatMoney(position.buyPrice)}</td>
                <td className={unavailable ? 'unavailable' : undefined}>
                  {unavailable || position.currentPrice == null
                    ? 'Price unavailable'
                    : formatMoney(position.currentPrice)}
                </td>
                <td>
                  {!unavailable && position.positionValue != null
                    ? formatMoney(position.positionValue)
                    : ''}
                </td>
                <td
                  className={
                    !unavailable && position.pnl != null
                      ? signClass(position.pnl)
                      : undefined
                  }
                >
                  {!unavailable && position.pnl != null
                    ? formatMoney(position.pnl)
                    : ''}
                </td>
                <td
                  className={
                    !unavailable && position.returnPct != null
                      ? signClass(position.returnPct)
                      : undefined
                  }
                >
                  {!unavailable && position.returnPct != null
                    ? formatPercent(position.returnPct)
                    : ''}
                </td>
                <td
                  className={
                    !unavailable &&
                    position.dailyChange != null &&
                    position.dailyChangePct != null
                      ? `daily-change ${signClass(position.dailyChange) ?? ''}`
                      : 'daily-change'
                  }
                >
                  {!unavailable &&
                  position.dailyChange != null &&
                  position.dailyChangePct != null
                    ? formatMoneyAndPercent(
                        position.dailyChange,
                        position.dailyChangePct,
                      )
                    : ''}
                </td>
                <td>
                  {!unavailable && position.portfolioPct != null
                    ? formatPercent(position.portfolioPct)
                    : ''}
                </td>
              </tr>
            );
          })}
          <tr>
            <th scope="row" className="text">
              Cash
            </th>
            <td />
            <td />
            <td />
            <td>{formatMoney(cash)}</td>
            <td />
            <td />
            <td className="daily-change" />
            <td>
              {portfolio.cashPct != null
                ? formatPercent(portfolio.cashPct)
                : ''}
            </td>
          </tr>
        </tbody>
        <tfoot>
          <tr>
            <th scope="row" className="text">
              Total
            </th>
            <td />
            <td />
            <td />
            <td>{formatMoney(totals.totalValue)}</td>
            <td className={signClass(totals.totalPnl)}>
              {formatMoney(totals.totalPnl)}
            </td>
            <td />
            <td
              className={`daily-change ${signClass(totals.totalDailyChange) ?? ''}`}
            >
              {formatMoney(totals.totalDailyChange)}
            </td>
            <td>
              {totals.totalPct != null ? formatPercent(totals.totalPct) : ''}
            </td>
          </tr>
        </tfoot>
      </table>
      {pricesAsOf && (
        <p className="prices-as-of">
          Prices as of {new Date(pricesAsOf).toLocaleString()}
        </p>
      )}
    </>
  );
}

export default PortfolioPage;
