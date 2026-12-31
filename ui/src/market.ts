import type { BookLevel, HistPoint, Quote } from './types';

const round = (x: number, d: number) => Number(x.toFixed(d));

export const mid = (q: Quote) => round((q.bid + q.ask) / 2, q.decimals + 1);
export const changePct = (q: Quote) => ((mid(q) - q.open) / q.open) * 100;

export function nextHistory(h: HistPoint[], q: Quote, max = 120): HistPoint[] {
  const px = mid(q);
  const last = h[h.length - 1];
  const vwap = last ? last.vwap + (px - last.vwap) * 0.05 : px;
  return [...h, { px, vwap }].slice(-max);
}

const ASK_SIZES = [200, 320, 440, 560];
const BID_SIZES = [210, 320, 430, 540];

/** Deterministic four-level depth: asks on NASDAQ, bids on IEX. Asks are returned best-last for top-down display. */
export function buildBook(q: Quote): { asks: BookLevel[]; bids: BookLevel[] } {
  const asks = ASK_SIZES.map((size, i) => ({ px: round(q.ask + q.tick * i, q.decimals), size, venue: 'NASDAQ' })).reverse();
  const bids = BID_SIZES.map((size, i) => ({ px: round(q.bid - q.tick * i, q.decimals), size, venue: 'IEX' }));
  return { asks, bids };
}

export const fmtPx = (q: Quote, v: number) => v.toFixed(q.decimals);
export const usd = (v: number) => '$' + Math.round(v).toLocaleString('en-US');
export const clock = () =>
  new Date().toLocaleTimeString('en-US', { hour12: false, timeZone: 'America/New_York' });
