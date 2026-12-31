import { useEffect, useState } from 'react';
import { mid } from '../market';
import { allPass, preTradeRisk, referencePrice } from '../risk';
import type { Limits, OrderType, Quote, Side, Ticket } from '../types';

interface Props {
  quote: Quote;
  killed: boolean;
  limits: Limits;
  disabled: boolean;
  onSubmit: (t: Ticket) => void;
}

const ORDER_TYPES: OrderType[] = ['LIMIT', 'MARKET', 'TWAP', 'VWAP'];
const VENUES = ['SOR', 'NASDAQ', 'NYSE', 'IEX'];
const ACCOUNTS = ['FUND-ALPHA', 'FUND-BETA', 'FUND-GAMMA'];

export function OrderTicket({ quote, killed, limits, disabled, onSubmit }: Props) {
  const [side, setSide] = useState<Side>('BUY');
  const [qty, setQty] = useState(500);
  const [type, setType] = useState<OrderType>('LIMIT');
  const [limit, setLimit] = useState(() => Number(mid(quote).toFixed(quote.decimals)));
  const [venue, setVenue] = useState('SOR');
  const [account, setAccount] = useState('FUND-ALPHA');

  useEffect(() => {
    setLimit(Number(mid(quote).toFixed(quote.decimals)));
  }, [quote.sym]); // eslint-disable-line react-hooks/exhaustive-deps

  const ticket: Ticket = { side, symbol: quote.sym, qty, type, limitPrice: type === 'LIMIT' ? limit : 0, venue, account };
  const checks = preTradeRisk(ticket, quote, killed, limits);
  const pass = allPass(checks);
  const notional = qty * referencePrice(ticket, quote);

  return (
    <section className="panel">
      <h3>
        Order Entry Ticket (EMS) <span className="badge">SOR Ready</span>
      </h3>

      <div className="side-toggle">
        <button className={side === 'BUY' ? 'buy active' : 'buy'} onClick={() => setSide('BUY')}>
          BUY
        </button>
        <button className={side === 'SELL' ? 'sell active' : 'sell'} onClick={() => setSide('SELL')}>
          SELL
        </button>
      </div>

      <div className="form">
        <label>
          Symbol
          <input value={quote.sym} readOnly />
        </label>
        <label>
          Quantity
          <input type="number" min={1} value={qty} onChange={(e) => setQty(Number(e.target.value))} />
        </label>
        <label>
          Order Type / Algo
          <select value={type} onChange={(e) => setType(e.target.value as OrderType)}>
            {ORDER_TYPES.map((t) => (
              <option key={t}>{t}</option>
            ))}
          </select>
        </label>
        <label>
          Limit Price
          <input
            type="number"
            step={quote.tick}
            value={limit}
            disabled={type !== 'LIMIT'}
            onChange={(e) => setLimit(Number(e.target.value))}
          />
        </label>
        <label>
          Venue
          <select value={venue} onChange={(e) => setVenue(e.target.value)}>
            {VENUES.map((v) => (
              <option key={v}>{v}</option>
            ))}
          </select>
        </label>
        <label>
          Account
          <select value={account} onChange={(e) => setAccount(e.target.value)}>
            {ACCOUNTS.map((a) => (
              <option key={a}>{a}</option>
            ))}
          </select>
        </label>
      </div>

      <div className={pass ? 'riskbox pass' : 'riskbox fail'}>
        <div className="riskbox-head">
          Pre-Trade Risk (SEC 15c3-5): <strong>{pass ? 'PASS' : 'FAIL'}</strong>
          <span className="mono">Notional ${Math.round(notional).toLocaleString('en-US')}</span>
        </div>
        <ul>
          {checks.map((c) => (
            <li key={c.rule} className={c.ok ? 'up' : 'down'}>
              {c.ok ? '✓' : '✗'} {c.rule} <span className="muted">{c.detail}</span>
            </li>
          ))}
        </ul>
      </div>

      <button className={side === 'BUY' ? 'submit buy' : 'submit sell'} disabled={disabled} onClick={() => onSubmit(ticket)}>
        Submit {side} {quote.sym}
      </button>
    </section>
  );
}
