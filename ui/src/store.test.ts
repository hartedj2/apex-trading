import { describe, expect, it } from 'vitest';
import { initialState, reducer } from './store';
import { AAPL, LIMITS } from './testData';
import type { ApiState } from './types';

const snapshot = (over: Partial<ApiState> = {}): ApiState => ({
  quotes: [AAPL],
  orders: [],
  audit: [],
  killed: false,
  killReason: null,
  auditVerified: true,
  auditCount: 0,
  limits: LIMITS,
  ...over,
});

const receive = (s = initialState, over: Partial<ApiState> = {}) =>
  reducer(s, { type: 'SNAPSHOT', server: snapshot(over) });

describe('reducer', () => {
  it('takes server state, including the kill switch, from snapshots', () => {
    const s = receive(undefined, { killed: true });
    expect(s.connected).toBe(true);
    expect(s.server?.killed).toBe(true);
  });

  it('adds a chart point only when prices move', () => {
    const first = receive();
    const orderEvent = receive(first);
    const tick = receive(orderEvent, { quotes: [{ ...AAPL, bid: 228.5, ask: 228.52 }] });
    expect(first.history.AAPL.length).toBe(1);
    expect(orderEvent.history.AAPL.length).toBe(1);
    expect(tick.history.AAPL.length).toBe(2);
  });

  it('keeps the last known state, marked disconnected, when the stream drops', () => {
    const s = reducer(receive(undefined, { killed: true }), { type: 'DISCONNECTED' });
    expect(s.connected).toBe(false);
    expect(s.server?.killed).toBe(true);
  });
});
