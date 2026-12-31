import type { Order } from '../types';

interface Props {
  orders: Order[];
  onCancel: (id: string) => void;
  onRoute: (id: string) => void;
}

export function Blotter({ orders, onCancel, onRoute }: Props) {
  return (
    <section className="panel">
      <h3>
        Active Order Blotter <span className="muted">Cancel working orders or route staged orders</span>
      </h3>
      <table className="grid">
        <thead>
          <tr>
            <th>Order ID</th>
            <th>Time</th>
            <th>Side</th>
            <th>Symbol</th>
            <th className="num">Qty</th>
            <th className="num">Filled</th>
            <th className="num">Px</th>
            <th>Type / Venue</th>
            <th>Status</th>
            <th>Action</th>
          </tr>
        </thead>
        <tbody>
          {orders.map((o) => (
            <tr key={o.id} title={o.rejectReason}>
              <td className="mono">{o.id}</td>
              <td className="mono">{o.time}</td>
              <td className={o.side === 'BUY' ? 'up' : 'down'}>{o.side}</td>
              <td className="strong">{o.symbol}</td>
              <td className="num mono">{o.qty}</td>
              <td className="num mono">{o.filled}</td>
              <td className="num mono">{(o.avgPx || o.price) > 0 ? (o.avgPx || o.price).toFixed(2) : 'MKT'}</td>
              <td>
                {o.type} / {o.venue}
              </td>
              <td>
                <span className={`status ${o.status.toLowerCase()}`}>{o.status}</span>
              </td>
              <td>
                {o.status === 'WORKING' && (
                  <button className="link" onClick={() => onCancel(o.id)}>
                    Cancel
                  </button>
                )}
                {o.status === 'STAGED' && (
                  <>
                    <button className="link" onClick={() => onRoute(o.id)}>
                      Route
                    </button>{' '}
                    <button className="link" onClick={() => onCancel(o.id)}>
                      Cancel
                    </button>
                  </>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  );
}
