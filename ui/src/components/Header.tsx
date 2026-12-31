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
  killed: boolean;
  onKill: () => void;
  onReset: () => void;
}

export function Header({ tab, onTab, killed, onKill, onReset }: Props) {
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
        <span className="muted">FIX 4.4 · 0.4ms</span>
        <span className="mono">{now} ET</span>
        {killed ? (
          <button className="kill resume" onClick={onReset}>
            RESUME TRADING
          </button>
        ) : (
          <button className="kill" onClick={onKill}>
            KILL SWITCH
          </button>
        )}
      </div>
    </header>
  );
}
