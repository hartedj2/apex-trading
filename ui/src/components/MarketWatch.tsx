import { changePct, fmtPx } from '../market';
import type { Quote } from '../types';

interface Props {
  quotes: Quote[];
  selected: string;
  onSelect: (sym: string) => void;
}

export function MarketWatch({ quotes, selected, onSelect }: Props) {
  return (
    <section className="panel">
      <h3>
        Market Watch (L1) <span className="badge live">LIVE</span>
      </h3>
      <table className="grid">
        <thead>
          <tr>
            <th>Sym</th>
            <th className="num">Bid</th>
            <th className="num">Ask</th>
            <th className="num">Chg%</th>
          </tr>
        </thead>
        <tbody>
          {quotes.map((q) => {
            const chg = changePct(q);
            return (
              <tr key={q.sym} className={q.sym === selected ? 'row-selected clickable' : 'clickable'} onClick={() => onSelect(q.sym)}>
                <td className="strong">{q.sym}</td>
                <td className="num mono">{fmtPx(q, q.bid)}</td>
                <td className="num mono">{fmtPx(q, q.ask)}</td>
                <td className={chg >= 0 ? 'num mono up' : 'num mono down'}>
                  {chg >= 0 ? '+' : ''}
                  {chg.toFixed(2)}%
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </section>
  );
}
