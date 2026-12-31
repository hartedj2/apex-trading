export type Side = 'BUY' | 'SELL' | 'SELL_SHORT';
export type OrderType = 'LIMIT' | 'MARKET' | 'TWAP' | 'VWAP';
/** Mirrors com.apextrade.domain.OrderStatus. */
export type OrderStatus = 'PENDING_RISK' | 'REJECTED' | 'WORKING' | 'PARTIALLY_FILLED' | 'FILLED' | 'CANCELED';

export const isOpen = (s: OrderStatus) => s === 'WORKING' || s === 'PARTIALLY_FILLED';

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
  rejectReason: string | null;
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

export interface AuditEntry {
  seq: number;
  time: string;
  /** Event name from the backend OMS, e.g. ORDER_RECEIVED, RISK_REJECT, FILL. */
  type: string;
  orderId: string | null;
  detail: string;
  hash: string;
}

export interface Limits {
  maxNotionalUsd: number;
  maxQty: number;
  collarBps: number;
  maxAdvBps: number;
}

/** Mirrors com.apextrade.api.Dtos.StateDto. Orders and audit are newest first. */
export interface ApiState {
  quotes: Quote[];
  orders: Order[];
  audit: AuditEntry[];
  killed: boolean;
  killReason: string | null;
  auditVerified: boolean;
  auditCount: number;
  limits: Limits;
}

/** Mirrors com.apextrade.api.Dtos.SubmitResponse. */
export interface SubmitResult {
  orderId: string;
  status: OrderStatus;
  duplicate: boolean;
  rejectReason: string | null;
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
