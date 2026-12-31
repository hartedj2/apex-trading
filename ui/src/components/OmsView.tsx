import { usd } from '../market';
import type { Order } from '../types';
import { Blotter } from './Blotter';

const SPLITS: { fund: string; pct: number }[] = [
  { fund: 'FUND-ALPHA', pct: 0.5 },
  { fund: 'FUND-BETA', pct: 0.3 },
  { fund: 'FUND-GAMMA', pct: 0.2 },
];

/** Splits a block fill pro-rata, giving any rounding remainder to the last fund so totals always tie out. */
function allocate(filled: number): number[] {
  const parts = SPLITS.map((s) => Math.floor(filled * s.pct));
  parts[parts.length - 1] += filled - parts.reduce((a, b) => a + b, 0);
  return parts;
}

interface Props {
  orders: Order[];
  onCancel: (id: string) => void;
  onRoute: (id: string) => void;
}

export function OmsView({ orders, onCancel, onRoute }: Props) {
  const filledOrders = orders.filter((o) => o.filled > 0);

  const net = new Map<string, { qty: number; cost: number }>();
  for (const o of filledOrders) {
    const sign = o.side === 'BUY' ? 1 : -1;
    const p = net.get(o.symbol) ?? { qty: 0, cost: 0 };
    net.set(o.symbol, { qty: p.qty + sign * o.filled, cost: p.cost + sign * o.filled * o.avgPx });
  }

  return (
    <div className="stack">
      <Blotter orders={orders} onCancel={onCancel} onRoute={onRoute} />

      <section className="panel">
        <h3>Net Positions</h3>
        <table className="grid">
          <thead>
            <tr>
              <th>Symbol</th>
              <th className="num">Net Qty</th>
              <th className="num">Net Cost</th>
            </tr>
          </thead>
          <tbody>
            {[...net.entries()].map(([sym, p]) => (
              <tr key={sym}>
                <td className="strong">{sym}</td>
                <td className={p.qty >= 0 ? 'num mono up' : 'num mono down'}>{p.qty}</td>
                <td className="num mono">{usd(p.cost)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      <section className="panel">
        <h3>
          Post-Trade Allocations <span className="muted">Block fills split across funds</span>
        </h3>
        <table className="grid">
          <thead>
            <tr>
              <th>Order</th>
              <th>Symbol</th>
              <th className="num">Filled</th>
              {SPLITS.map((s) => (
                <th key={s.fund} className="num">
                  {s.fund} ({s.pct * 100}%)
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {filledOrders.map((o) => {
              const parts = allocate(o.filled);
              return (
                <tr key={o.id}>
                  <td className="mono">{o.id}</td>
                  <td className="strong">{o.symbol}</td>
                  <td className="num mono">{o.filled}</td>
                  {parts.map((p, i) => (
                    <td key={SPLITS[i].fund} className="num mono">
                      {p}
                    </td>
                  ))}
                </tr>
              );
            })}
          </tbody>
        </table>
      </section>
    </div>
  );
}
