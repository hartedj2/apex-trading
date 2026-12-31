import type { BookLevel, HistPoint, Quote } from './types';

export const SEED_QUOTES: Quote[] = [
  { sym: 'AAPL', name: 'Apple Inc.', bid: 228.44, ask: 228.46, open: 225.65, adv: 50_000_000, tick: 0.02, decimals: 2 },
  { sym: 'MSFT', name: 'Microsoft Corp.', bid: 432.1, ask: 432.18, open: 428.46, adv: 22_000_000, tick: 0.08, decimals: 2 },
  { sym: 'NVDA', name: 'NVIDIA Corp.', bid: 138.9, ask: 138.94, open: 139.48, adv: 190_000_000, tick: 0.04, decimals: 2 },
  { sym: 'SPY', name: 'SPDR S&P 500 ETF', bid: 598.2, ask: 598.22, open: 596.35, adv: 70_000_000, tick: 0.02, decimals: 2 },
  { sym: 'JPM', name: 'JPMorgan Chase', bid: 244.5, ask: 244.55, open: 242.87, adv: 9_000_000, tick: 0.05, decimals: 2 },
  { sym: 'EURUSD', name: 'Euro / US Dollar', bid: 1.0842, ask: 1.0843, open: 1.0829, adv: 5_000_000_000, tick: 0.0001, decimals: 4 },
];

const round = (x: number, d: number) => Number(x.toFixed(d));

export const mid = (q: Quote) => round((q.bid + q.ask) / 2, q.decimals + 1);
export const changePct = (q: Quote) => ((mid(q) - q.open) / q.open) * 100;

/** Random-walk step. `shock` is a standard-normal-ish draw supplied by the caller to keep reducers pure. */
export function nextQuote(q: Quote, shock: number): Quote {
  const m = mid(q) * (1 + shock * 0.0003);
  const half = q.tick / 2;
  return { ...q, bid: round(m - half, q.decimals), ask: round(m + half, q.decimals) };
}

export function seedHistory(q: Quote, points = 90): HistPoint[] {
  const m = mid(q);
  const out: HistPoint[] = [];
  let vwap = m;
  for (let i = 0; i < points; i++) {
    const px = m * (1 + Math.sin(i / 7) * 0.0012 + Math.sin(i / 3) * 0.0004 - ((points - i) / points) * 0.0006);
    vwap += (px - vwap) * 0.05;
    out.push({ px, vwap });
  }
  return out;
}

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
