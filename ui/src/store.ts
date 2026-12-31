import { nextHistory } from './market';
import type { ApiState, HistPoint, Quote } from './types';

/** The backend owns quotes, orders, audit and the kill switch. The UI only adds what is local to this screen. */
export interface State {
  /** Last snapshot received, or null before the first one. */
  server: ApiState | null;
  /** False whenever `server` may be out of date. */
  connected: boolean;
  /** Built up from live quotes; the backend does not serve price history. */
  history: Record<string, HistPoint[]>;
  selected: string;
}

export type Action =
  | { type: 'SNAPSHOT'; server: ApiState }
  | { type: 'DISCONNECTED' }
  | { type: 'SELECT'; symbol: string };

export const initialState: State = { server: null, connected: false, history: {}, selected: 'AAPL' };

/** Snapshots also arrive on order events, when prices have not moved; those must not add chart points. */
const pricesMoved = (prev: Quote[] | undefined, next: Quote[]) =>
  !prev || next.some((q, i) => q.sym !== prev[i]?.sym || q.bid !== prev[i].bid || q.ask !== prev[i].ask);

export function reducer(s: State, a: Action): State {
  switch (a.type) {
    case 'SNAPSHOT': {
      const { quotes } = a.server;
      const history = pricesMoved(s.server?.quotes, quotes)
        ? Object.fromEntries(quotes.map((q) => [q.sym, nextHistory(s.history[q.sym] ?? [], q)]))
        : s.history;
      return { ...s, server: a.server, connected: true, history };
    }
    case 'DISCONNECTED':
      return { ...s, connected: false };
    case 'SELECT':
      return { ...s, selected: a.symbol };
  }
}
