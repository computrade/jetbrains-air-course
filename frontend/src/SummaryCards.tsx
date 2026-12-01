import type { components } from './api/generated/schema';
import { formatMoney, formatPercent, signClass } from './format';

type PortfolioSummary = components['schemas']['PortfolioSummary'];

function Card({
  title,
  value,
  tone,
}: {
  title: string;
  value: string;
  tone?: 'gain' | 'loss' | undefined;
}) {
  return (
    <li className="summary-card">
      <h2 className="summary-card-title">{title}</h2>
      <p className={tone ? `summary-card-value ${tone}` : 'summary-card-value'}>
        {value}
      </p>
    </li>
  );
}

function performerCard(
  title: string,
  performer: PortfolioSummary['bestPerformer'],
) {
  return (
    <Card
      title={title}
      value={
        performer
          ? `${performer.symbol} ${formatPercent(performer.returnPct)}`
          : '—'
      }
      tone={performer ? signClass(performer.returnPct) : undefined}
    />
  );
}

function SummaryCards({ summary }: { summary: PortfolioSummary }) {
  const { totalValue, invested, pnl, returnPct, excludedPositions } = summary;

  return (
    <section aria-label="Portfolio summary">
      <ul className="summary-cards">
        <Card title="Total value" value={formatMoney(totalValue)} />
        <Card title="Invested" value={formatMoney(invested)} />
        <Card title="P&L ($)" value={formatMoney(pnl)} tone={signClass(pnl)} />
        <Card
          title="Return (%)"
          value={returnPct != null ? formatPercent(returnPct) : '—'}
          tone={returnPct != null ? signClass(returnPct) : undefined}
        />
        {performerCard('Best performer', summary.bestPerformer)}
        {performerCard('Worst performer', summary.worstPerformer)}
      </ul>
      {excludedPositions > 0 && (
        <p className="summary-note">
          Excludes {excludedPositions} position(s) with unavailable prices.
        </p>
      )}
    </section>
  );
}

export default SummaryCards;
