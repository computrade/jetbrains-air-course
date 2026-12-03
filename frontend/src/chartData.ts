import type { components } from './api/generated/schema';
import { formatMoney, formatPercent, signClass } from './format';

type Portfolio = components['schemas']['Portfolio'];

export type ChartRow = {
  label: string;
  value: number;
  display: string;
  kind: 'stock' | 'cash';
};

export type ReturnRow = {
  label: string;
  value: number;
  display: string;
  tone: 'gain' | 'loss' | undefined;
};

function byValueThenLabel(a: { label: string; value: number }, b: typeof a) {
  return b.value - a.value || a.label.localeCompare(b.label);
}

export function positionValueRows(portfolio: Portfolio): ChartRow[] {
  const rows: ChartRow[] = [];
  for (const position of portfolio.positions) {
    if (position.priceStatus === 'OK' && position.positionValue != null) {
      rows.push({
        label: position.symbol,
        value: Number(position.positionValue),
        display: formatMoney(position.positionValue),
        kind: 'stock',
      });
    }
  }
  if (/[1-9]/.test(portfolio.cash)) {
    rows.push({
      label: 'Cash',
      value: Number(portfolio.cash),
      display: formatMoney(portfolio.cash),
      kind: 'cash',
    });
  }
  return rows.sort(byValueThenLabel);
}

export function portfolioShareRows(portfolio: Portfolio): ChartRow[] {
  const rows: ChartRow[] = [];
  for (const position of portfolio.positions) {
    if (position.priceStatus === 'OK' && position.portfolioPct != null) {
      rows.push({
        label: position.symbol,
        value: Number(position.portfolioPct),
        display: formatPercent(position.portfolioPct),
        kind: 'stock',
      });
    }
  }
  if (portfolio.cashPct != null) {
    rows.push({
      label: 'Cash',
      value: Number(portfolio.cashPct),
      display: formatPercent(portfolio.cashPct),
      kind: 'cash',
    });
  }
  return rows.sort(byValueThenLabel);
}

export function returnRows(portfolio: Portfolio): ReturnRow[] {
  const rows: ReturnRow[] = [];
  for (const position of portfolio.positions) {
    if (position.priceStatus === 'OK' && position.returnPct != null) {
      rows.push({
        label: position.symbol,
        value: Number(position.returnPct),
        display: formatPercent(position.returnPct),
        tone: signClass(position.returnPct),
      });
    }
  }
  return rows.sort(byValueThenLabel);
}
