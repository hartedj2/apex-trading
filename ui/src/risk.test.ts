import { describe, expect, it } from 'vitest';
import { SEED_QUOTES } from './market';
import { allPass, preTradeRisk } from './risk';
import type { Ticket } from './types';

const aapl = SEED_QUOTES[0];
const ticket = (over: Partial<Ticket> = {}): Ticket => ({
  side: 'BUY',
  symbol: 'AAPL',
  qty: 500,
  type: 'LIMIT',
  limitPrice: 228.45,
  venue: 'SOR',
  account: 'FUND-ALPHA',
  ...over,
});

describe('preTradeRisk', () => {
  it('passes the default ticket', () => {
    expect(allPass(preTradeRisk(ticket(), aapl, false))).toBe(true);
  });

  it('rejects notional above $1M', () => {
    const checks = preTradeRisk(ticket({ qty: 5000 }), aapl, false);
    expect(checks.find((c) => c.rule === 'NOTIONAL_CAP')?.ok).toBe(false);
  });

  it('accepts notional just under the cap', () => {
    expect(allPass(preTradeRisk(ticket({ qty: 4000 }), aapl, false))).toBe(true);
  });

  it('rejects fat-finger limit prices', () => {
    const checks = preTradeRisk(ticket({ limitPrice: 250 }), aapl, false);
    expect(checks.find((c) => c.rule === 'PRICE_COLLAR')?.ok).toBe(false);
  });

  it('rejects everything when the kill switch is engaged', () => {
    expect(allPass(preTradeRisk(ticket(), aapl, true))).toBe(false);
  });
});
