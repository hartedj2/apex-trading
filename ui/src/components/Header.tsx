import { useEffect, useState } from 'react';
import { clock } from '../market';

export type Tab = 'ems' | 'oms' | 'risk';

const TABS: { id: Tab; label: string }[] = [
  { id: 'ems', label: 'Execution Desk (EMS)' },
  { id: 'oms', label: 'OMS Blotter & Allocations' },
  { id: 'risk', label: 'Risk Engine & Audit Log' },
];

interface Props {
  tab: Tab;
  onTab: (t: Tab) => void;
  connected: boolean;
  killed: boolean;
  /** A halt or resume request is awaiting the backend's answer. */
  switching: boolean;
  onKill: () => void;
  onReset: () => void;
}

export function Header({ tab, onTab, connected, killed, switching, onKill, onReset }: Props) {
  const [now, setNow] = useState(clock());
  useEffect(() => {
    const t = setInterval(() => setNow(clock()), 1000);
    return () => clearInterval(t);
  }, []);

  return (
    <header className="header">
      <div className="brand">
        Apex<span>Trade</span>
      </div>
      <nav className="tabs">
        {TABS.map((t) => (
          <button key={t.id} className={tab === t.id ? 'tab active' : 'tab'} onClick={() => onTab(t.id)}>
            {t.label}
          </button>
        ))}
      </nav>
      <div className="header-right">
        <span className={connected ? 'up' : 'down'}>● {connected ? 'Connected (simulated market)' : 'Disconnected'}</span>
        <span className="mono">{now} ET</span>
        {killed ? (
          <button className="kill resume" onClick={onReset} disabled={switching || !connected}>
            {switching ? 'RESUMING…' : 'RESUME TRADING'}
          </button>
        ) : (
          <button className="kill" onClick={onKill} disabled={switching}>
            {switching ? 'HALTING…' : 'KILL SWITCH'}
          </button>
        )}
      </div>
    </header>
  );
}
