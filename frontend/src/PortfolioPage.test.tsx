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
      dailyChange: '120.50',
      dailyChangePct: '1.23',
      portfolioPct: '44.84',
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
      dailyChange: '-80.10',
      dailyChangePct: '-0.75',
      portfolioPct: '36.54',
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
  pricesAsOf: '2026-11-29T10:15:00Z',
  priceWarning: '1 price is unavailable and is left out of the totals.',
};

const summary = {
  totalValue: '25881.00',
  invested: '23864.50',
  pnl: '2016.50',
  returnPct: '8.45',
  bestPerformer: { symbol: 'AAPL', returnPct: '28.77' },
  worstPerformer: { symbol: 'NVDA', returnPct: '-5.74' },
  excludedPositions: 1,
  pricesAsOf: '2026-11-29T10:15:00Z',
};

function mockApi(
  summaryResult: object | Error = { data: summary },
  portfolioResult: object = { data: portfolio },
) {
  vi.mocked(apiClient.GET).mockImplementation((async (path: string) => {
    if (path === '/portfolio/summary') {
      if (summaryResult instanceof Error) {
        throw summaryResult;
      }
      return { response: new Response(), ...summaryResult };
    }
    return { response: new Response(), ...portfolioResult };
  }) as never);
}

function renderPage(markLoggedOut = () => {}) {
  render(<PortfolioPage />, {
    wrapper: createWrapper(makeAuth(loggedInState, { markLoggedOut })),
  });
}

const inTable = (text: string) =>
  within(screen.getByRole('table')).getByText(text);
const findInTable = async (text: string) =>
  within(await screen.findByRole('table')).getByText(text);

describe('portfolio page', () => {
  beforeEach(() => {
    vi.mocked(apiClient.GET).mockReset();
    mockApi();
  });

  it('shows the columns in the spreadsheet order', async () => {
    renderPage();
    await findInTable('AAPL');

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
      'Daily change',
      '% of portfolio',
    ]);
    expect(apiClient.GET).toHaveBeenCalledWith('/portfolio');
  });

  it('formats values, and adds Cash and Total rows', async () => {
    renderPage();
    const aapl = (await findInTable('AAPL')).closest('tr')!;
    const cells = within(aapl).getAllByRole('cell');
    expect(cells.map((c) => c.textContent)).toEqual([
      '50',
      '$180.25',
      '$232.10',
      '$11,605.00',
      '$2,592.50',
      '28.77%',
      '$120.50 (1.23%)',
      '44.84%',
    ]);

    const cash = inTable('Cash').closest('tr')!;
    const cashCells = within(cash).getAllByRole('cell');
    expect(cashCells.map((cell) => cell.textContent)).toEqual([
      '',
      '',
      '',
      '$4,820.00',
      '',
      '',
      '',
      '18.62%',
    ]);
    const total = inTable('Total').closest('tr')!;
    expect(within(total).getByText('$25,881.00')).toBeInTheDocument();
    expect(within(total).getByText('$2,016.50')).toHaveClass('gain');
    expect(within(total).getByText('$40.40')).toHaveClass('gain');
    expect(within(cash).getByText('18.62%')).toBeInTheDocument();
    expect(within(total).getByText('100.00%')).toBeInTheDocument();
  });

  it('shows the % of portfolio column without gain or loss colour', async () => {
    renderPage();
    const aapl = (await findInTable('AAPL')).closest('tr')!;
    const nvda = inTable('NVDA').closest('tr')!;
    const cash = inTable('Cash').closest('tr')!;
    const total = inTable('Total').closest('tr')!;
    for (const [row, text] of [
      [aapl, '44.84%'],
      [nvda, '36.54%'],
      [cash, '18.62%'],
      [total, '100.00%'],
    ] as const) {
      const cell = within(row).getByText(text);
      expect(cell).not.toHaveClass('gain');
      expect(cell).not.toHaveClass('loss');
    }
  });

  it('leaves Cash and Total empty when the shares are null', async () => {
    vi.mocked(apiClient.GET).mockImplementation((async (path: string) =>
      path === '/portfolio/summary'
        ? { data: summary, response: new Response() }
        : {
            data: {
              ...portfolio,
              cashPct: null,
              totals: { ...portfolio.totals, totalPct: null },
            },
            response: new Response(),
          }) as never);
    renderPage();
    const cash = (await findInTable('Cash')).closest('tr')!;
    const total = inTable('Total').closest('tr')!;
    expect(within(cash).getAllByRole('cell').at(-1)).toHaveTextContent('');
    expect(within(total).getAllByRole('cell').at(-1)).toHaveTextContent('');
    expect(screen.queryByText('100.00%')).not.toBeInTheDocument();
  });

  it('colors positive green and negative red', async () => {
    renderPage();
    const aapl = (await findInTable('AAPL')).closest('tr')!;
    expect(within(aapl).getByText('$2,592.50')).toHaveClass('gain');
    expect(within(aapl).getByText('28.77%')).toHaveClass('gain');
    expect(within(aapl).getByText('$120.50 (1.23%)')).toHaveClass('gain');

    const nvda = inTable('NVDA').closest('tr')!;
    expect(within(nvda).getByText('-$576.00')).toHaveClass('loss');
    expect(within(nvda).getByText('-5.74%')).toHaveClass('loss');
    expect(within(nvda).getByText('-$80.10 (-0.75%)')).toHaveClass('loss');
  });

  it('does not color a zero daily change', async () => {
    const zeroPortfolio = {
      ...portfolio,
      positions: portfolio.positions.map((position) =>
        position.symbol === 'NVDA'
          ? { ...position, dailyChange: '0.00', dailyChangePct: '0.00' }
          : position,
      ),
      totals: { ...portfolio.totals, totalDailyChange: '120.50' },
    };
    mockApi({ data: summary }, { data: zeroPortfolio });
    renderPage();

    const nvda = (await findInTable('NVDA')).closest('tr')!;
    const dailyChange = within(nvda).getByText('$0.00 (0.00%)');
    expect(dailyChange).not.toHaveClass('gain');
    expect(dailyChange).not.toHaveClass('loss');
  });

  it('leaves a priced position daily change cell empty when values are null', async () => {
    const noDailyChangePortfolio = {
      ...portfolio,
      positions: portfolio.positions.map((position) =>
        position.symbol === 'AAPL'
          ? { ...position, dailyChange: null, dailyChangePct: null }
          : position,
      ),
    };
    mockApi({ data: summary }, { data: noDailyChangePortfolio });
    renderPage();

    const aapl = (await findInTable('AAPL')).closest('tr')!;
    const dailyChange = within(aapl).getAllByRole('cell').at(-2)!;
    expect(dailyChange).toBeEmptyDOMElement();
    expect(dailyChange).not.toHaveClass('gain');
    expect(dailyChange).not.toHaveClass('loss');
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

  it('shows the charts between the summary cards and the table', async () => {
    renderPage();
    const charts = await screen.findByRole('region', {
      name: 'Portfolio charts',
    });
    const cards = screen.getByRole('region', { name: 'Portfolio summary' });
    const table = screen.getByRole('table');
    expect(
      cards.compareDocumentPosition(charts) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();
    expect(
      charts.compareDocumentPosition(table) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();
  });

  describe('summary cards', () => {
    const region = () =>
      screen.findByRole('region', { name: 'Portfolio summary' });
    const card = (title: string) =>
      screen.getByRole('heading', { name: title }).closest('li')!;

    it('shows six cards in order with formatted values', async () => {
      renderPage();
      const cards = await region();
      const titles = within(cards)
        .getAllByRole('heading', { level: 2 })
        .map((h) => h.textContent);
      expect(titles).toEqual([
        'Total value',
        'Invested',
        'P&L ($)',
        'Return (%)',
        'Best performer',
        'Worst performer',
      ]);
      expect(apiClient.GET).toHaveBeenCalledWith('/portfolio/summary');
      expect(within(card('Total value')).getByText('$25,881.00')).toBeVisible();
      expect(within(card('Invested')).getByText('$23,864.50')).toBeVisible();
      expect(within(card('P&L ($)')).getByText('$2,016.50')).toBeVisible();
      expect(within(card('Return (%)')).getByText('8.45%')).toBeVisible();
    });

    it('colors gains green and losses red', async () => {
      renderPage();
      await region();
      expect(within(card('P&L ($)')).getByText('$2,016.50')).toHaveClass(
        'gain',
      );
      expect(within(card('Return (%)')).getByText('8.45%')).toHaveClass('gain');
      expect(
        within(card('Best performer')).getByText('AAPL 28.77%'),
      ).toHaveClass('gain');
      expect(
        within(card('Worst performer')).getByText('NVDA -5.74%'),
      ).toHaveClass('loss');
      const total = within(card('Total value')).getByText('$25,881.00');
      expect(total).not.toHaveClass('gain');
      expect(total).not.toHaveClass('loss');
    });

    it('colors a negative P&L and return red', async () => {
      mockApi({ data: { ...summary, pnl: '-100.00', returnPct: '-1.20' } });
      renderPage();
      await region();
      expect(within(card('P&L ($)')).getByText('-$100.00')).toHaveClass('loss');
      expect(within(card('Return (%)')).getByText('-1.20%')).toHaveClass(
        'loss',
      );
    });

    it('shows a dash when nothing is priced', async () => {
      mockApi({
        data: {
          totalValue: '4820.00',
          invested: '0.00',
          pnl: '0.00',
          returnPct: null,
          bestPerformer: null,
          worstPerformer: null,
          excludedPositions: 3,
          pricesAsOf: null,
        },
      });
      renderPage();
      await region();
      expect(within(card('Return (%)')).getByText('—')).toBeVisible();
      expect(within(card('Best performer')).getByText('—')).toBeVisible();
      expect(within(card('Worst performer')).getByText('—')).toBeVisible();
      const pnl = within(card('P&L ($)')).getByText('$0.00');
      expect(pnl).not.toHaveClass('gain');
      expect(pnl).not.toHaveClass('loss');
    });

    it('shows the excluded note when positions are excluded', async () => {
      renderPage();
      expect(
        await within(await region()).findByText(
          'Excludes 1 position(s) with unavailable prices.',
        ),
      ).toBeVisible();
    });

    it('omits the excluded note when nothing is excluded', async () => {
      mockApi({ data: { ...summary, excludedPositions: 0 } });
      renderPage();
      const cards = await region();
      expect(within(cards).queryByText(/^Excludes /)).not.toBeInTheDocument();
    });

    it('shows an error in place of the cards while the table still shows', async () => {
      mockApi({
        error: { message: 'boom' },
        response: new Response(null, { status: 500 }),
      });
      renderPage();
      expect(
        await screen.findByText('Could not load the summary.'),
      ).toBeVisible();
      expect(inTable('AAPL')).toBeInTheDocument();
      expect(
        screen.queryByRole('region', { name: 'Portfolio summary' }),
      ).not.toBeInTheDocument();
    });

    it('shows the error when the summary request throws', async () => {
      mockApi(new Error('Network error'));
      renderPage();
      expect(
        await screen.findByText('Could not load the summary.'),
      ).toBeVisible();
      expect(inTable('AAPL')).toBeInTheDocument();
    });

    it('treats a 401 on the summary as logged out', async () => {
      mockApi({ response: new Response(null, { status: 401 }) });
      const markLoggedOut = vi.fn();
      renderPage(markLoggedOut);
      await waitFor(() => expect(markLoggedOut).toHaveBeenCalled());
    });
  });
});
