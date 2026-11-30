import { render, screen, waitFor, within } from '@testing-library/react';
import { createWrapper, loggedInState, makeAuth } from './test/authWrapper';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import PortfolioPage from './PortfolioPage';
import { apiClient } from './api/client';

vi.mock('./api/client', () => ({
  apiClient: {
    GET: vi.fn(),
  },
}));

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
      priceStatus: 'OK',
    },
    {
      symbol: 'NVDA',
      shares: 80,
      buyPrice: '125.40',
      currentPrice: '118.20',
      positionValue: '9456.00',
      pnl: '-576.00',
      returnPct: '-5.74',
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
      priceStatus: 'UNAVAILABLE',
    },
  ],
  cash: '4820.00',
  totals: { totalValue: '25881.00', totalPnl: '2016.50', excludedPositions: 1 },
  pricesAsOf: '2026-11-29T10:15:00Z',
  priceWarning: '1 price is unavailable and is left out of the totals.',
};

function renderPage(markLoggedOut = () => {}) {
  render(<PortfolioPage />, {
    wrapper: createWrapper(makeAuth(loggedInState, { markLoggedOut })),
  });
}

describe('portfolio page', () => {
  beforeEach(() => {
    vi.mocked(apiClient.GET).mockReset();
    vi.mocked(apiClient.GET).mockResolvedValue({
      data: portfolio,
      response: new Response(),
    } as never);
  });

  it('shows the columns in the spreadsheet order', async () => {
    renderPage();
    await screen.findByText('AAPL');

    const headers = screen
      .getAllByRole('columnheader')
      .map((header) => header.textContent);
    expect(headers).toEqual([
      'Stock',
      'Shares',
      'Buy price',
      'Current price',
      'Position value',
      'P&L ($)',
      'Return (%)',
    ]);
    expect(apiClient.GET).toHaveBeenCalledWith('/portfolio');
  });

  it('formats values, and adds Cash and Total rows', async () => {
    renderPage();
    const aapl = (await screen.findByText('AAPL')).closest('tr')!;
    const cells = within(aapl).getAllByRole('cell');
    expect(cells.map((c) => c.textContent)).toEqual([
      '50',
      '$180.25',
      '$232.10',
      '$11,605.00',
      '$2,592.50',
      '28.77%',
    ]);

    const cash = screen.getByText('Cash').closest('tr')!;
    expect(within(cash).getByText('$4,820.00')).toBeInTheDocument();
    const total = screen.getByText('Total').closest('tr')!;
    expect(within(total).getByText('$25,881.00')).toBeInTheDocument();
    expect(within(total).getByText('$2,016.50')).toHaveClass('gain');
  });

  it('colors positive green and negative red', async () => {
    renderPage();
    const aapl = (await screen.findByText('AAPL')).closest('tr')!;
    expect(within(aapl).getByText('$2,592.50')).toHaveClass('gain');
    expect(within(aapl).getByText('28.77%')).toHaveClass('gain');

    const nvda = screen.getByText('NVDA').closest('tr')!;
    expect(within(nvda).getByText('-$576.00')).toHaveClass('loss');
    expect(within(nvda).getByText('-5.74%')).toHaveClass('loss');
  });

  it('shows Price unavailable, the warning and the price time', async () => {
    renderPage();
    const meta = (await screen.findByText('META')).closest('tr')!;
    expect(within(meta).getByText('Price unavailable')).toBeInTheDocument();
    const cells = within(meta).getAllByRole('cell');
    expect(cells.map((c) => c.textContent)).toEqual([
      '18',
      '$540.20',
      'Price unavailable',
      '',
      '',
      '',
    ]);
    expect(screen.getByRole('alert')).toHaveTextContent(
      '1 price is unavailable and is left out of the totals.',
    );
    expect(screen.getByText(/^Prices as of /)).toBeInTheDocument();
  });

  it('treats a 401 as logged out', async () => {
    vi.mocked(apiClient.GET).mockResolvedValue({
      data: undefined,
      response: new Response(null, { status: 401 }),
    } as never);
    const markLoggedOut = vi.fn();
    renderPage(markLoggedOut);
    await waitFor(() => expect(markLoggedOut).toHaveBeenCalled());
  });

  it('shows an error when the request fails', async () => {
    vi.mocked(apiClient.GET).mockRejectedValue(new Error('Network error'));
    renderPage();
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Could not load your portfolio',
    );
  });
});
