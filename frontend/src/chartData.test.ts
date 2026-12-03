import { describe, expect, it } from 'vitest';
import type { components } from './api/generated/schema';
import { portfolioShareRows, positionValueRows, returnRows } from './chartData';

type Portfolio = components['schemas']['Portfolio'];

function stock(
  symbol: string,
  value: string,
  pct: string,
  ret: string,
): Portfolio['positions'][number] {
  return {
    symbol,
    shares: 1,
    buyPrice: '1.00',
    currentPrice: '1.00',
    positionValue: value,
    pnl: '0.00',
    returnPct: ret,
    dailyChange: '0.00',
    dailyChangePct: '0.00',
    portfolioPct: pct,
    priceStatus: 'OK',
  } as Portfolio['positions'][number];
}

const unpriced = {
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
} as unknown as Portfolio['positions'][number];

function make(overrides: Partial<Portfolio> = {}): Portfolio {
  return {
    owner: 'demo',
    positions: [
      stock('NVDA', '9456.00', '36.54', '-5.74'),
      stock('AAPL', '11605.00', '44.84', '28.77'),
      unpriced,
    ],
    cash: '4820.00',
    cashPct: '18.62',
    totals: {
      totalValue: '25881.00',
      totalPnl: '0.00',
      totalDailyChange: '0.00',
      excludedPositions: 1,
      totalPct: '100.00',
    },
    ...overrides,
  } as Portfolio;
}

describe('positionValueRows', () => {
  it('sorts largest first, includes Cash, leaves out unpriced', () => {
    const rows = positionValueRows(make());
    expect(rows.map((r) => r.label)).toEqual(['AAPL', 'NVDA', 'Cash']);
    expect(rows[0]).toEqual({
      label: 'AAPL',
      value: 11605,
      display: '$11,605.00',
      kind: 'stock',
    });
    expect(rows[2]?.kind).toBe('cash');
  });

  it('sorts Cash among stocks and breaks ties by symbol', () => {
    const rows = positionValueRows(
      make({
        positions: [
          stock('MSFT', '100.00', '1', '1'),
          stock('AAPL', '100.00', '1', '1'),
        ],
        cash: '500.00',
      }),
    );
    expect(rows.map((r) => r.label)).toEqual(['Cash', 'AAPL', 'MSFT']);
  });
});

describe('portfolioShareRows', () => {
  it('uses the API percentages in the same order, with Cash', () => {
    const rows = portfolioShareRows(make());
    expect(rows.map((r) => r.label)).toEqual(['AAPL', 'NVDA', 'Cash']);
    expect(rows[0]?.display).toBe('44.84%');
    expect(rows[0]?.value).toBe(44.84);
    expect(rows[2]?.kind).toBe('cash');
  });

  it('is empty when nothing is priced and cashPct is null', () => {
    expect(
      portfolioShareRows(make({ positions: [unpriced], cashPct: null })),
    ).toEqual([]);
  });

  it('shows only Cash when no stock is priced', () => {
    const rows = portfolioShareRows(
      make({ positions: [unpriced], cashPct: '100.00' }),
    );
    expect(rows.map((r) => r.label)).toEqual(['Cash']);
  });
});

describe('returnRows', () => {
  it('sorts best first, never includes Cash or unpriced', () => {
    const rows = returnRows(make());
    expect(rows.map((r) => r.label)).toEqual(['AAPL', 'NVDA']);
    expect(rows.map((r) => r.tone)).toEqual(['gain', 'loss']);
    expect(rows[1]?.display).toBe('-5.74%');
  });

  it('has no tone for zero and breaks ties by symbol', () => {
    const rows = returnRows(
      make({
        positions: [
          stock('MSFT', '1.00', '1', '0.00'),
          stock('AAPL', '1.00', '1', '0.00'),
        ],
      }),
    );
    expect(rows.map((r) => r.label)).toEqual(['AAPL', 'MSFT']);
    expect(rows.every((r) => r.tone === undefined)).toBe(true);
  });

  it('is empty when nothing is priced', () => {
    expect(returnRows(make({ positions: [unpriced] }))).toEqual([]);
  });
});
