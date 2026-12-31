import { SEED_QUOTES, mid, nextHistory, nextQuote, seedHistory } from './market';
import { allPass, preTradeRisk } from './risk';
import type { AuditEntry, AuditKind, HistPoint, Order, Quote, Ticket } from './types';

export interface State {
  quotes: Quote[];
  history: Record<string, HistPoint[]>;
  orders: Order[];
  audit: AuditEntry[];
  killed: boolean;
  selected: string;
  nextOrderNo: number;
  nextSeq: number;
}

export type Action =
  | { type: 'TICK'; shocks: number[]; now: string }
  | { type: 'SELECT'; symbol: string }
  | { type: 'SUBMIT'; ticket: Ticket; now: string }
  | { type: 'CANCEL'; id: string; now: string }
  | { type: 'ROUTE'; id: string; now: string }
  | { type: 'KILL'; now: string }
  | { type: 'RESET_KILL'; now: string };

const SEED_ORDERS: Order[] = [
  { id: 'ORD-1044', time: '15:41:50', side: 'BUY', symbol: 'SPY', qty: 1000, filled: 0, price: 598.0, avgPx: 0, type: 'LIMIT', venue: 'NYSE', account: 'FUND-ALPHA', status: 'STAGED' },
  { id: 'ORD-1043', time: '15:41:22', side: 'BUY', symbol: 'AAPL', qty: 300, filled: 100, price: 228.4, avgPx: 228.4, type: 'TWAP', venue: 'SOR', account: 'FUND-ALPHA', status: 'WORKING' },
  { id: 'ORD-1042', time: '15:40:05', side: 'SELL', symbol: 'NVDA', qty: 150, filled: 150, price: 138.92, avgPx: 138.92, type: 'LIMIT', venue: 'IEX', account: 'FUND-BETA', status: 'FILLED' },
  { id: 'ORD-1041', time: '15:38:12', side: 'BUY', symbol: 'MSFT', qty: 400, filled: 400, price: 432.12, avgPx: 432.12, type: 'VWAP', venue: 'SOR', account: 'FUND-ALPHA', status: 'FILLED' },
];

export function initialState(): State {
  return {
    quotes: SEED_QUOTES,
    history: Object.fromEntries(SEED_QUOTES.map((q) => [q.sym, seedHistory(q)])),
    orders: SEED_ORDERS,
    audit: [{ seq: 1, time: '09:30:00', kind: 'SESSION', detail: 'Session opened; risk limits loaded' }],
    killed: false,
    selected: 'AAPL',
    nextOrderNo: 1045,
    nextSeq: 2,
  };
}

function log(s: State, now: string, kind: AuditKind, detail: string, orderId?: string): State {
  const entry: AuditEntry = { seq: s.nextSeq, time: now, kind, detail, orderId };
  return { ...s, audit: [entry, ...s.audit].slice(0, 200), nextSeq: s.nextSeq + 1 };
}

interface FillStep {
  qty: number;
  px: number;
}

function fillStep(o: Order, q: Quote): FillStep | null {
  if (o.status !== 'WORKING') return null;
  const buy = o.side === 'BUY';
  const touch = buy ? q.ask : q.bid;
  const leaves = o.qty - o.filled;
  if (o.type === 'TWAP' || o.type === 'VWAP') {
    return { qty: Math.min(leaves, Math.max(1, Math.ceil(o.qty * 0.2))), px: mid(q) };
  }
  if (o.type === 'MARKET') return { qty: leaves, px: touch };
  const marketable = buy ? o.price >= touch : o.price <= touch;
  return marketable ? { qty: leaves, px: touch } : null;
}

function applyFill(o: Order, f: FillStep): Order {
  const filled = o.filled + f.qty;
  return {
    ...o,
    filled,
    avgPx: (o.avgPx * o.filled + f.px * f.qty) / filled,
    status: filled >= o.qty ? 'FILLED' : 'WORKING',
  };
}

function runFills(s: State, now: string): State {
  let next = s;
  const orders = s.orders.map((o) => {
    const q = next.quotes.find((x) => x.sym === o.symbol);
    if (!q) return o;
    const f = fillStep(o, q);
    if (!f) return o;
    const updated = applyFill(o, f);
    next = log(next, now, 'FILL', `${f.qty} @ ${f.px.toFixed(q.decimals)} ${o.venue} -> ${updated.status}`, o.id);
    return updated;
  });
  return { ...next, orders };
}

const describeFailures = (checks: ReturnType<typeof preTradeRisk>) =>
  checks
    .filter((c) => !c.ok)
    .map((c) => `${c.rule}: ${c.detail}`)
    .join('; ');

function riskAndRoute(s: State, order: Order, now: string): State {
  const q = s.quotes.find((x) => x.sym === order.symbol);
  if (!q) return s;
  const ticket: Ticket = {
    side: order.side,
    symbol: order.symbol,
    qty: order.qty,
    type: order.type,
    limitPrice: order.price,
    venue: order.venue,
    account: order.account,
  };
  const checks = preTradeRisk(ticket, q, s.killed);
  if (!allPass(checks)) {
    const reason = describeFailures(checks);
    const rejected: Order = { ...order, status: 'REJECTED', rejectReason: reason };
    const replaced = s.orders.some((o) => o.id === order.id)
      ? s.orders.map((o) => (o.id === order.id ? rejected : o))
      : [rejected, ...s.orders];
    return log({ ...s, orders: replaced }, now, 'RISK_REJECT', reason, order.id);
  }
  const working: Order = { ...order, status: 'WORKING' };
  const replaced = s.orders.some((o) => o.id === order.id)
    ? s.orders.map((o) => (o.id === order.id ? working : o))
    : [working, ...s.orders];
  let next = log({ ...s, orders: replaced }, now, 'RISK_PASS', `${checks.length} checks passed`, order.id);
  next = log(next, now, 'ROUTE', `${order.side} ${order.qty} ${order.symbol} -> ${order.venue}`, order.id);
  return runFills(next, now);
}

export function reducer(s: State, a: Action): State {
  switch (a.type) {
    case 'SELECT':
      return { ...s, selected: a.symbol };

    case 'TICK': {
      const quotes = s.quotes.map((q, i) => nextQuote(q, a.shocks[i] ?? 0));
      const history = Object.fromEntries(
        quotes.map((q) => [q.sym, nextHistory(s.history[q.sym] ?? [], q)]),
      );
      return runFills({ ...s, quotes, history }, a.now);
    }

    case 'SUBMIT': {
      const t = a.ticket;
      const order: Order = {
        id: `ORD-${s.nextOrderNo}`,
        time: a.now,
        side: t.side,
        symbol: t.symbol,
        qty: t.qty,
        filled: 0,
        price: t.type === 'LIMIT' ? t.limitPrice : 0,
        avgPx: 0,
        type: t.type,
        venue: t.venue,
        account: t.account,
        status: 'STAGED',
      };
      return riskAndRoute({ ...s, nextOrderNo: s.nextOrderNo + 1 }, order, a.now);
    }

    case 'ROUTE': {
      const order = s.orders.find((o) => o.id === a.id);
      return order && order.status === 'STAGED' ? riskAndRoute(s, order, a.now) : s;
    }

    case 'CANCEL': {
      const order = s.orders.find((o) => o.id === a.id);
      if (!order || (order.status !== 'WORKING' && order.status !== 'STAGED')) return s;
      const orders = s.orders.map((o) => (o.id === a.id ? { ...o, status: 'CANCELED' as const } : o));
      return log({ ...s, orders }, a.now, 'CANCEL', `Canceled with ${order.qty - order.filled} unfilled`, a.id);
    }

    case 'KILL': {
      const open = s.orders.filter((o) => o.status === 'WORKING' || o.status === 'STAGED').length;
      const orders = s.orders.map((o) =>
        o.status === 'WORKING' || o.status === 'STAGED' ? { ...o, status: 'CANCELED' as const } : o,
      );
      return log({ ...s, orders, killed: true }, a.now, 'KILL', `Kill switch engaged; ${open} open orders canceled`);
    }

    case 'RESET_KILL':
      return log({ ...s, killed: false }, a.now, 'RESET', 'Kill switch reset; trading resumed');
  }
}
