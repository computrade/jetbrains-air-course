import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { components } from './api/generated/schema';
import PortfolioCharts from './PortfolioCharts';

type Portfolio = components['schemas']['Portfolio'];

const portfolio = {
  owner: 'demo',
  positions: [
    {
      symbol: 'AAPL',
      shares: 50,
      buyPrice: '180.25',
      currentPrice: '232.10',
      positionValue: '11605.00',
      pnl: '2592.50',
      returnPct: '28.77',
      dailyChange: '120.50',
      dailyChangePct: '1.23',
      portfolioPct: '44.84',
      priceStatus: 'OK',
    },
    {
      symbol: 'META',
      shares: 18,
      buyPrice: '540.20',
      currentPrice: null,
      positionValue: null,
      pnl: null,
      returnPct: null,
      dailyChange: null,
      dailyChangePct: null,
      priceStatus: 'UNAVAILABLE',
    },
  ],
  cash: '4820.00',
  cashPct: '18.62',
  totals: {
    totalValue: '25881.00',
    totalPnl: '2016.50',
    totalDailyChange: '40.40',
    excludedPositions: 1,
    totalPct: '100.00',
  },
} as unknown as Portfolio;

describe('PortfolioCharts', () => {
  it('renders the section, heading and three figure captions', () => {
    render(<PortfolioCharts portfolio={portfolio} />);
    const section = screen.getByRole('region', { name: 'Portfolio charts' });
    expect(section).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Charts' })).toBeVisible();
    expect(screen.getAllByRole('figure')).toHaveLength(3);
    for (const title of ['Position value', 'Portfolio share', 'Return (%)']) {
      expect(screen.getByText(title)).toBeInTheDocument();
    }
  });

  it('shows the excluded note only when positions are excluded', () => {
    const { rerender } = render(<PortfolioCharts portfolio={portfolio} />);
    expect(
      screen.getByText('Excludes 1 position(s) with unavailable prices.'),
    ).toBeVisible();
    rerender(
      <PortfolioCharts
        portfolio={{
          ...portfolio,
          totals: { ...portfolio.totals, excludedPositions: 0 },
        }}
      />,
    );
    expect(screen.queryByText(/^Excludes /)).not.toBeInTheDocument();
  });

  it('shows No returns to show when only cash is left', () => {
    render(
      <PortfolioCharts
        portfolio={{ ...portfolio, positions: [portfolio.positions[1]!] }}
      />,
    );
    expect(screen.getByText('No returns to show.')).toBeVisible();
  });

  it('shows No chart data yet for an empty portfolio', () => {
    render(
      <PortfolioCharts
        portfolio={{
          ...portfolio,
          positions: [],
          cash: '0.00',
          cashPct: null,
          totals: { ...portfolio.totals, excludedPositions: 0 },
        }}
      />,
    );
    expect(screen.getByText('No chart data yet.')).toBeVisible();
  });
});
