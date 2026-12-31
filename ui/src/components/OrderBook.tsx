import { buildBook, fmtPx, mid } from '../market';
import type { Quote } from '../types';

export function OrderBook({ quote }: { quote: Quote }) {
  const { asks, bids } = buildBook(quote);
  const spread = quote.ask - quote.bid;

  return (
    <section className="panel">
      <h3>
        Level 2 Order Book <span className="badge">{quote.sym}</span>
      </h3>
      <table className="grid">
        <tbody>
          {asks.map((l) => (
            <tr key={'a' + l.px}>
              <td className="down mono">{fmtPx(quote, l.px)}</td>
              <td className="num mono">{l.size}</td>
              <td className="muted">{l.venue}</td>
            </tr>
          ))}
          <tr className="spread-row">
            <td colSpan={3}>
              Spread: {spread.toFixed(quote.decimals)} · Mid: {fmtPx(quote, mid(quote))}
            </td>
          </tr>
          {bids.map((l) => (
            <tr key={'b' + l.px}>
              <td className="up mono">{fmtPx(quote, l.px)}</td>
              <td className="num mono">{l.size}</td>
              <td className="muted">{l.venue}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  );
}
