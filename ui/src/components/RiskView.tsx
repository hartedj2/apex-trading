import { usd } from '../market';
import { isOpen, type ApiState } from '../types';

interface Props {
  server: ApiState;
}

export function RiskView({ server }: Props) {
  const { orders, audit, killed, limits, auditVerified, auditCount } = server;
  const open = orders.filter((o) => isOpen(o.status)).length;
  const rejected = orders.filter((o) => o.status === 'REJECTED').length;
  const grossFilled = orders.reduce((sum, o) => sum + o.filled * o.avgPx, 0);

  return (
    <div className="stack">
      <div className="kpis">
        <div className="kpi">
          <span className="muted">Gross Filled Notional</span>
          <strong className="mono">{usd(grossFilled)}</strong>
        </div>
        <div className="kpi">
          <span className="muted">Open Orders</span>
          <strong className="mono">{open}</strong>
        </div>
        <div className="kpi">
          <span className="muted">Risk Rejects</span>
          <strong className="mono">{rejected}</strong>
        </div>
        <div className={killed ? 'kpi bad' : 'kpi'}>
          <span className="muted">Kill Switch</span>
          <strong>{killed ? 'ENGAGED' : 'Armed'}</strong>
        </div>
      </div>

      <section className="panel">
        <h3>Pre-Trade Rule Engine (SEC 15c3-5)</h3>
        <table className="grid">
          <thead>
            <tr>
              <th>Rule</th>
              <th className="num">Limit</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td>Max order notional</td>
              <td className="num mono">{usd(limits.maxNotionalUsd)}</td>
            </tr>
            <tr>
              <td>Max order quantity</td>
              <td className="num mono">{limits.maxQty.toLocaleString('en-US')}</td>
            </tr>
            <tr>
              <td>Price collar vs. mid</td>
              <td className="num mono">{limits.collarBps} bps</td>
            </tr>
            <tr>
              <td>ADV participation</td>
              <td className="num mono">{limits.maxAdvBps} bps</td>
            </tr>
          </tbody>
        </table>
      </section>

      <section className="panel">
        <h3>
          Audit Stream{' '}
          <span className={auditVerified ? 'up' : 'down'}>
            {auditVerified ? 'Hash chain verified' : 'HASH CHAIN BROKEN'}
          </span>
          <span className="muted">
            Showing {audit.length} of {auditCount} events
          </span>
        </h3>
        <table className="grid">
          <thead>
            <tr>
              <th className="num">Seq</th>
              <th>Time</th>
              <th>Event</th>
              <th>Order</th>
              <th>Detail</th>
            </tr>
          </thead>
          <tbody>
            {audit.map((a) => (
              <tr key={a.seq}>
                <td className="num mono">{a.seq}</td>
                <td className="mono">{a.time}</td>
                <td>
                  <span className={`status ${a.type.toLowerCase()}`}>{a.type}</span>
                </td>
                <td className="mono">{a.orderId ?? '—'}</td>
                <td>{a.detail}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </div>
  );
}
