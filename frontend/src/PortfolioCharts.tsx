import {
  Bar,
  BarChart,
  Cell,
  Legend,
  Pie,
  PieChart,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import type { components } from './api/generated/schema';
import {
  portfolioShareRows,
  positionValueRows,
  returnRows,
  type ChartRow,
} from './chartData';

type Portfolio = components['schemas']['Portfolio'];

const STOCK_BLUE = '#2563eb';
const CASH_GREY = '#9aa5b1';
const GAIN_GREEN = '#1a9c3c';
const LOSS_RED = '#d62828';
const PIE_COLORS = [
  '#2563eb',
  '#f59e0b',
  '#8b5cf6',
  '#0891b2',
  '#db2777',
  '#65a30d',
  '#ea580c',
  '#4f46e5',
  '#0d9488',
  '#a16207',
];

function pieColors(rows: ChartRow[]): string[] {
  let stockIndex = 0;
  return rows.map((row) =>
    row.kind === 'cash'
      ? CASH_GREY
      : PIE_COLORS[stockIndex++ % PIE_COLORS.length]!,
  );
}

function dollarTick(value: number): string {
  return Math.abs(value) >= 1000
    ? `$${Math.round(value / 1000)}k`
    : `$${value}`;
}

function PortfolioCharts({ portfolio }: { portfolio: Portfolio }) {
  const valueRows = positionValueRows(portfolio);
  const shareRows = portfolioShareRows(portfolio);
  const returns = returnRows(portfolio);
  const excluded = portfolio.totals.excludedPositions;
  const hasData = valueRows.length > 0 || shareRows.length > 0;
  const colors = pieColors(shareRows);

  return (
    <section aria-label="Portfolio charts" className="portfolio-charts">
      <h2>Charts</h2>
      {excluded > 0 && (
        <p className="charts-note">
          Excludes {excluded} position(s) with unavailable prices.
        </p>
      )}
      {!hasData && returns.length === 0 ? (
        <p>No chart data yet.</p>
      ) : (
        <div className="charts-grid">
          <figure>
            <figcaption>Position value</figcaption>
            <ResponsiveContainer width="100%" height={300}>
              <BarChart data={valueRows}>
                <XAxis dataKey="label" />
                <YAxis tickFormatter={dollarTick} />
                <Tooltip
                  formatter={(_value, _name, item) => [
                    (item.payload as ChartRow).display,
                    (item.payload as ChartRow).label,
                  ]}
                  separator=": "
                />
                <Bar dataKey="value">
                  {valueRows.map((row) => (
                    <Cell
                      key={row.label}
                      fill={row.kind === 'cash' ? CASH_GREY : STOCK_BLUE}
                    />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          </figure>
          <figure>
            <figcaption>Portfolio share</figcaption>
            <ResponsiveContainer width="100%" height={300}>
              <PieChart>
                <Pie
                  data={shareRows}
                  dataKey="value"
                  nameKey="label"
                  label={false}
                >
                  {shareRows.map((row, index) => (
                    <Cell key={row.label} fill={colors[index] ?? CASH_GREY} />
                  ))}
                </Pie>
                <Tooltip
                  formatter={(_value, _name, item) => [
                    (item.payload as ChartRow).display,
                    (item.payload as ChartRow).label,
                  ]}
                  separator=": "
                />
                <Legend
                  formatter={(_value, entry) => {
                    const row = (entry as { payload?: ChartRow }).payload;
                    return row ? `${row.label} ${row.display}` : String(_value);
                  }}
                />
              </PieChart>
            </ResponsiveContainer>
          </figure>
          <figure className="charts-wide">
            <figcaption>Return (%)</figcaption>
            {returns.length === 0 ? (
              <p>No returns to show.</p>
            ) : (
              <ResponsiveContainer width="100%" height={320}>
                <BarChart data={returns} layout="vertical">
                  <XAxis
                    type="number"
                    tickFormatter={(value: number) => `${value}%`}
                  />
                  <YAxis type="category" dataKey="label" />
                  <Tooltip
                    formatter={(_value, _name, item) => [
                      (item.payload as { display: string }).display,
                      (item.payload as { label: string }).label,
                    ]}
                    separator=": "
                  />
                  <ReferenceLine x={0} stroke="#64748b" />
                  <Bar dataKey="value">
                    {returns.map((row) => (
                      <Cell
                        key={row.label}
                        fill={
                          row.tone === 'gain'
                            ? GAIN_GREEN
                            : row.tone === 'loss'
                              ? LOSS_RED
                              : CASH_GREY
                        }
                      />
                    ))}
                  </Bar>
                </BarChart>
              </ResponsiveContainer>
            )}
          </figure>
        </div>
      )}
    </section>
  );
}

export default PortfolioCharts;
