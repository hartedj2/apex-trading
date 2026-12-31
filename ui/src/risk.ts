import { mid } from './market';
import type { Limits, Quote, RiskCheck, Ticket } from './types';

export function referencePrice(t: Ticket, q: Quote): number {
  if (t.type === 'LIMIT' && t.limitPrice > 0) return t.limitPrice;
  return t.side === 'BUY' ? q.ask : q.bid;
}

/**
 * Client-side preview of the server-side SEC 15c3-5 gate, using the limits the backend sends. The backend remains the
 * authority and also checks rules that are not previewed here (restricted list, Reg SHO).
 */
export function preTradeRisk(t: Ticket, q: Quote, killed: boolean, limits: Limits): RiskCheck[] {
  const notional = t.qty * referencePrice(t, q);
  const m = mid(q);
  const checks: RiskCheck[] = [];

  checks.push({
    rule: 'KILL_SWITCH',
    ok: !killed,
    detail: killed ? 'Trading halted by operator' : 'Not engaged',
  });
  checks.push({
    rule: 'MAX_QTY',
    ok: Number.isInteger(t.qty) && t.qty > 0 && t.qty <= limits.maxQty,
    detail: `${t.qty.toLocaleString('en-US')} / ${limits.maxQty.toLocaleString('en-US')}`,
  });
  checks.push({
    rule: 'NOTIONAL_CAP',
    ok: notional <= limits.maxNotionalUsd,
    detail: `$${Math.round(notional).toLocaleString('en-US')} / $${limits.maxNotionalUsd.toLocaleString('en-US')}`,
  });

  if (t.type === 'LIMIT') {
    const bps = (Math.abs(t.limitPrice - m) / m) * 10_000;
    checks.push({
      rule: 'PRICE_COLLAR',
      ok: t.limitPrice > 0 && bps <= limits.collarBps,
      detail: `${bps.toFixed(0)} bps from mid (max ${limits.collarBps})`,
    });
  }

  const advBps = (t.qty / q.adv) * 10_000;
  checks.push({
    rule: 'ADV_PARTICIPATION',
    ok: advBps <= limits.maxAdvBps,
    detail: `${advBps.toFixed(2)} bps of ADV (max ${limits.maxAdvBps})`,
  });

  return checks;
}

export const allPass = (checks: RiskCheck[]) => checks.every((c) => c.ok);
