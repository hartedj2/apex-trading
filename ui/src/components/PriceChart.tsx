import { changePct, fmtPx, mid } from '../market';
import type { HistPoint, Quote } from '../types';

const W = 600;
const H = 180;

function path(values: number[], lo: number, hi: number): string {
  const span = hi - lo || 1;
  return values
    .map((v, i) => {
      const x = (i / Math.max(1, values.length - 1)) * W;
      const y = H - ((v - lo) / span) * (H - 16) - 8;
      return `${i === 0 ? 'M' : 'L'}${x.toFixed(1)},${y.toFixed(1)}`;
    })
    .join(' ');
}

interface Props {
  quote: Quote;
  history: HistPoint[];
}

export function PriceChart({ quote, history }: Props) {
  const all = history.flatMap((p) => [p.px, p.vwap]);
  const lo = Math.min(...all);
  const hi = Math.max(...all);
  const chg = changePct(quote);

  return (
    <section className="panel">
      <h3>
        {quote.sym} · {quote.name} (live + VWAP)
        <span className="price mono">
          {fmtPx(quote, mid(quote))}{' '}
          <span className={chg >= 0 ? 'up' : 'down'}>
            {chg >= 0 ? '+' : ''}
            {chg.toFixed(2)}%
          </span>
        </span>
      </h3>
      <svg className="chart" viewBox={`0 0 ${W} ${H}`} preserveAspectRatio="none" role="img" aria-label={`${quote.sym} price chart`}>
        <path d={path(history.map((p) => p.vwap), lo, hi)} fill="none" stroke="var(--amber)" strokeWidth="1.5" />
        <path d={path(history.map((p) => p.px), lo, hi)} fill="none" stroke="var(--green)" strokeWidth="1.5" />
      </svg>
      <div className="legend">
        <span className="up">● Price</span> <span className="amber">● VWAP (proxy)</span>
      </div>
    </section>
  );
}
