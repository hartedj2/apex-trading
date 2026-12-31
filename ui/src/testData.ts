import type { Limits, Quote } from './types';

/** Fixtures for tests only. */
export const AAPL: Quote = {
  sym: 'AAPL', name: 'Apple Inc.', bid: 228.44, ask: 228.46, open: 225.65, adv: 50_000_000, tick: 0.02, decimals: 2,
};

export const LIMITS: Limits = { maxNotionalUsd: 1_000_000, maxQty: 100_000, collarBps: 500, maxAdvBps: 500 };
