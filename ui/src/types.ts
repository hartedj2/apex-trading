export type Side = 'BUY' | 'SELL';
export type OrderType = 'LIMIT' | 'MARKET' | 'TWAP' | 'VWAP';
export type OrderStatus = 'STAGED' | 'WORKING' | 'FILLED' | 'CANCELED' | 'REJECTED';

export interface Quote {
  sym: string;
  name: string;
  bid: number;
  ask: number;
  open: number;
  /** Average daily volume (units). */
  adv: number;
  tick: number;
  decimals: number;
}

export interface Order {
  id: string;
  time: string;
  side: Side;
  symbol: string;
  qty: number;
  filled: number;
  /** Limit price, or 0 when none. */
  price: number;
  /** Volume-weighted average fill price. */
  avgPx: number;
  type: OrderType;
  venue: string;
  account: string;
  status: OrderStatus;
  rejectReason?: string;
}

export interface Ticket {
  side: Side;
  symbol: string;
  qty: number;
  type: OrderType;
  limitPrice: number;
  venue: string;
  account: string;
}

export type AuditKind =
  | 'SESSION'
  | 'RISK_PASS'
  | 'RISK_REJECT'
  | 'ROUTE'
  | 'FILL'
  | 'CANCEL'
  | 'KILL'
  | 'RESET';

export interface AuditEntry {
  seq: number;
  time: string;
  kind: AuditKind;
  orderId?: string;
  detail: string;
}

export interface RiskCheck {
  rule: string;
  ok: boolean;
  detail: string;
}

export interface HistPoint {
  px: number;
  vwap: number;
}

export interface BookLevel {
  px: number;
  size: number;
  venue: string;
}
