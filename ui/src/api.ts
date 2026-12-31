import type { ApiState, SubmitResult, Ticket } from './types';

const REQUEST_TIMEOUT_MS = 5000;
/** The backend pushes a snapshot every second, so this much silence means the prices on screen are stale. */
export const STALE_AFTER_MS = 5000;
const RECONNECT_MS = 1000;

/** The backend answered and refused the request, so nothing happened. */
export class ApiError extends Error {}

/** No usable answer (network failure, timeout or gateway error): the request may or may not have taken effect. */
export class UnconfirmedError extends Error {}

async function post<T>(path: string, body?: unknown): Promise<T> {
  let res: Response;
  let data: { error?: string } | null;
  try {
    res = await fetch(path, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
      signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
    });
    data = await res.json();
  } catch {
    throw new UnconfirmedError('no response from the backend');
  }
  if (res.ok && data) return data as T;
  if (res.status >= 500 || !data) throw new UnconfirmedError(data?.error ?? `HTTP ${res.status}`);
  throw new ApiError(data.error ?? `HTTP ${res.status}`);
}

export const submitOrder = (t: Ticket, clientOrderId: string) =>
  post<SubmitResult>('/api/orders', {
    clientOrderId,
    account: t.account,
    symbol: t.symbol,
    side: t.side,
    quantity: t.qty,
    type: t.type,
    limitPrice: t.type === 'LIMIT' ? t.limitPrice : null,
    venue: t.venue,
  });

export const cancelOrder = (id: string) => post(`/api/orders/${encodeURIComponent(id)}/cancel`);
export const engageKill = () => post('/api/kill');
export const resumeTrading = () => post('/api/resume');

/**
 * Streams state snapshots until the returned function is called. Reconnects by itself: EventSource gives up for good
 * on an HTTP error (e.g. the dev proxy while the backend is down) and never notices a connection that goes silent.
 */
export function subscribe(onState: (s: ApiState) => void, onDown: () => void): () => void {
  let source: EventSource;
  let watchdog: ReturnType<typeof setTimeout>;
  let retry: ReturnType<typeof setTimeout>;

  const down = () => {
    source.close();
    clearTimeout(watchdog);
    onDown();
    retry = setTimeout(connect, RECONNECT_MS);
  };
  const connect = () => {
    source = new EventSource('/api/events');
    watchdog = setTimeout(down, STALE_AFTER_MS);
    source.addEventListener('state', (e) => {
      clearTimeout(watchdog);
      watchdog = setTimeout(down, STALE_AFTER_MS);
      onState(JSON.parse((e as MessageEvent<string>).data));
    });
    source.onerror = down;
  };

  connect();
  return () => {
    source.close();
    clearTimeout(watchdog);
    clearTimeout(retry);
  };
}
