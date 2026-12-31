import { useEffect, useReducer, useState } from 'react';
import { Blotter } from './components/Blotter';
import { Header, type Tab } from './components/Header';
import { MarketWatch } from './components/MarketWatch';
import { OmsView } from './components/OmsView';
import { OrderBook } from './components/OrderBook';
import { OrderTicket } from './components/OrderTicket';
import { PriceChart } from './components/PriceChart';
import { RiskView } from './components/RiskView';
import { clock } from './market';
import { initialState, reducer } from './store';

/** Approximate standard-normal draw (Irwin–Hall). Kept outside the reducer so reducers stay pure. */
const shock = () => (Math.random() + Math.random() + Math.random() - 1.5) * 2;

export default function App() {
  const [state, dispatch] = useReducer(reducer, undefined, initialState);
  const [tab, setTab] = useState<Tab>('ems');

  useEffect(() => {
    const t = setInterval(
      () => dispatch({ type: 'TICK', shocks: Array.from({ length: 6 }, shock), now: clock() }),
      1000,
    );
    return () => clearInterval(t);
  }, []);

  const quote = state.quotes.find((q) => q.sym === state.selected) ?? state.quotes[0];
  const onCancel = (id: string) => dispatch({ type: 'CANCEL', id, now: clock() });
  const onRoute = (id: string) => dispatch({ type: 'ROUTE', id, now: clock() });

  return (
    <div className="app">
      <Header
        tab={tab}
        onTab={setTab}
        killed={state.killed}
        onKill={() => dispatch({ type: 'KILL', now: clock() })}
        onReset={() => dispatch({ type: 'RESET_KILL', now: clock() })}
      />
      {state.killed && <div className="banner">TRADING HALTED: kill switch engaged. All open orders were canceled.</div>}

      <main className="main">
        {tab === 'ems' && (
          <div className="ems">
            <MarketWatch
              quotes={state.quotes}
              selected={state.selected}
              onSelect={(symbol) => dispatch({ type: 'SELECT', symbol })}
            />
            <div className="center">
              <PriceChart quote={quote} history={state.history[quote.sym] ?? []} />
              <OrderBook quote={quote} />
            </div>
            <OrderTicket
              quote={quote}
              killed={state.killed}
              onSubmit={(ticket) => dispatch({ type: 'SUBMIT', ticket, now: clock() })}
            />
            <div className="bottom">
              <Blotter orders={state.orders} onCancel={onCancel} onRoute={onRoute} />
            </div>
          </div>
        )}
        {tab === 'oms' && <OmsView orders={state.orders} onCancel={onCancel} onRoute={onRoute} />}
        {tab === 'risk' && <RiskView orders={state.orders} audit={state.audit} killed={state.killed} />}
      </main>
    </div>
  );
}
