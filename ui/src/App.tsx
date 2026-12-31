import { useEffect, useReducer, useRef, useState } from 'react';
import { UnconfirmedError, cancelOrder, engageKill, resumeTrading, submitOrder, subscribe } from './api';
import { Blotter } from './components/Blotter';
import { Header, type Tab } from './components/Header';
import { MarketWatch } from './components/MarketWatch';
import { OmsView } from './components/OmsView';
import { OrderBook } from './components/OrderBook';
import { OrderTicket } from './components/OrderTicket';
import { PriceChart } from './components/PriceChart';
import { RiskView } from './components/RiskView';
import { initialState, reducer } from './store';
import { isOpen, type Ticket } from './types';

const message = (e: unknown) => (e instanceof Error ? e.message : String(e));

export default function App() {
  const [state, dispatch] = useReducer(reducer, initialState);
  const [tab, setTab] = useState<Tab>('ems');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [switching, setSwitching] = useState(false);
  /** A submit whose outcome is unknown. Resending the same ticket reuses its id, so it cannot create a second order. */
  const unconfirmed = useRef<{ ticket: string; id: string } | null>(null);

  useEffect(
    () => subscribe((server) => dispatch({ type: 'SNAPSHOT', server }), () => dispatch({ type: 'DISCONNECTED' })),
    [],
  );

  const { server, connected } = state;
  const killed = server?.killed ?? false;

  const onSubmit = async (ticket: Ticket) => {
    const key = JSON.stringify(ticket);
    const id = unconfirmed.current?.ticket === key ? unconfirmed.current.id : crypto.randomUUID();
    setSubmitting(true);
    setError(null);
    try {
      const result = await submitOrder(ticket, id);
      unconfirmed.current = null;
      if (result.status === 'REJECTED') setError(`Order ${result.orderId} rejected: ${result.rejectReason}`);
      else if (result.duplicate) setError(`Order ${result.orderId} had already been received; no second order was created.`);
    } catch (e) {
      if (e instanceof UnconfirmedError) {
        unconfirmed.current = { ticket: key, id };
        setError(`Order NOT confirmed (${message(e)}). Check the blotter; resubmitting the same ticket is safe.`);
      } else {
        setError(`Order not accepted: ${message(e)}`);
      }
    } finally {
      setSubmitting(false);
    }
  };

  const onCancel = async (id: string) => {
    setError(null);
    try {
      await cancelOrder(id);
    } catch (e) {
      setError(`Cancel of ${id} NOT confirmed: ${message(e)}`);
    }
  };

  /** The halted/live display only ever follows backend snapshots, never the click itself. */
  const onSwitch = async (kill: boolean) => {
    setSwitching(true);
    setError(null);
    try {
      await (kill ? engageKill() : resumeTrading());
    } catch (e) {
      setError(
        kill
          ? `KILL SWITCH NOT CONFIRMED (${message(e)}). Trading may still be live. Try again.`
          : `Resume NOT confirmed: ${message(e)}`,
      );
    } finally {
      setSwitching(false);
    }
  };

  const quote = server?.quotes.find((q) => q.sym === state.selected) ?? server?.quotes[0];
  const openOrders = server?.orders.filter((o) => isOpen(o.status)).length ?? 0;

  return (
    <div className="app">
      <Header
        tab={tab}
        onTab={setTab}
        connected={connected}
        killed={killed}
        switching={switching}
        onKill={() => onSwitch(true)}
        onReset={() => onSwitch(false)}
      />
      {!connected && (
        <div className="banner" role="alert">
          {server
            ? 'BACKEND DISCONNECTED: prices, orders and halt status below may be out of date. Reconnecting…'
            : 'Connecting to the backend…'}
        </div>
      )}
      {killed && (
        <div className="banner" role="alert">
          TRADING HALTED: kill switch engaged.{' '}
          {openOrders === 0 ? 'No open orders remain.' : `${openOrders} order(s) still open.`}
        </div>
      )}
      {error && (
        <div className="banner" role="alert">
          {error}{' '}
          <button className="link" onClick={() => setError(null)}>
            Dismiss
          </button>
        </div>
      )}

      {server && quote && (
        <main className="main">
          {tab === 'ems' && (
            <div className="ems">
              <MarketWatch
                quotes={server.quotes}
                connected={connected}
                selected={quote.sym}
                onSelect={(symbol) => dispatch({ type: 'SELECT', symbol })}
              />
              <div className="center">
                <PriceChart quote={quote} history={state.history[quote.sym] ?? []} />
                <OrderBook quote={quote} />
              </div>
              <OrderTicket
                quote={quote}
                killed={killed}
                limits={server.limits}
                disabled={!connected || submitting}
                onSubmit={onSubmit}
              />
              <div className="bottom">
                <Blotter orders={server.orders} onCancel={onCancel} />
              </div>
            </div>
          )}
          {tab === 'oms' && <OmsView orders={server.orders} onCancel={onCancel} />}
          {tab === 'risk' && <RiskView server={server} />}
        </main>
      )}
    </div>
  );
}
