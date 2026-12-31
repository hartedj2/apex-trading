import { mid } from './market';
import type { Quote, RiskCheck, Ticket } from './types';

/** Mirrors com.apextrade.risk.RiskLimits.defaults() on the Java side. */
export const LIMITS = {
  maxNotionalUsd: 1_000_000,
  maxQty: 100_000,
  collarBps: 500,
  maxAdvBps: 500,
};

export function referencePrice(t: Ticket, q: Quote): number {
  if (t.type === 'LIMIT' && t.limitPrice > 0) return t.limitPrice;
  return t.side === 'BUY' ? q.ask : q.bid;
}

/** Client-side preview of the server-side SEC 15c3-5 gate. The backend remains the authority. */
export function preTradeRisk(t: Ticket, q: Quote, killed: boolean): RiskCheck[] {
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
    ok: t.qty > 0 && t.qty <= LIMITS.maxQty,
    detail: `${t.qty.toLocaleString('en-US')} / ${LIMITS.maxQty.toLocaleString('en-US')}`,
  });
  checks.push({
    rule: 'NOTIONAL_CAP',
    ok: notional <= LIMITS.maxNotionalUsd,
    detail: `$${Math.round(notional).toLocaleString('en-US')} / $${LIMITS.maxNotionalUsd.toLocaleString('en-US')}`,
  });

  if (t.type === 'LIMIT') {
    const bps = (Math.abs(t.limitPrice - m) / m) * 10_000;
    checks.push({
      rule: 'PRICE_COLLAR',
      ok: t.limitPrice > 0 && bps <= LIMITS.collarBps,
      detail: `${bps.toFixed(0)} bps from mid (max ${LIMITS.collarBps})`,
    });
  }

  const advBps = (t.qty / q.adv) * 10_000;
  checks.push({
    rule: 'ADV_PARTICIPATION',
    ok: advBps <= LIMITS.maxAdvBps,
    detail: `${advBps.toFixed(2)} bps of ADV (max ${LIMITS.maxAdvBps})`,
  });

  return checks;
}

export const allPass = (checks: RiskCheck[]) => checks.every((c) => c.ok);
