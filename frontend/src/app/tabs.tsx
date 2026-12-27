import { useId, useState, type KeyboardEvent, type ReactNode } from 'react';

export interface Tab {
  readonly id: string;
  readonly label: string;
  readonly content: ReactNode;
  /** A tab whose content the person may not see at all is left out, but the content stays mounted. */
  readonly hidden?: boolean;
}

// Tabs whose panels all stay mounted: input typed in one tab and loads of another are not lost by switching.
export function Tabs({ label, tabs, selected, onSelect }: {
  readonly label: string;
  readonly tabs: readonly Tab[];
  /** The page chooses the tab itself, for example from its address; without it the tabs keep the choice. */
  readonly selected?: string;
  readonly onSelect?: (id: string) => void;
}) {
  const base = useId();
  const shown = tabs.filter((tab) => !tab.hidden);
  const [own, setOwn] = useState(tabs[0]?.id ?? '');
  const chosen = selected ?? own;
  const setChosen = onSelect ?? setOwn;
  const active = shown.some((tab) => tab.id === chosen) ? chosen : shown[0]?.id ?? '';

  // Arrow keys, Home and End move between the tabs, as the pattern for tabs expects.
  function move(event: KeyboardEvent) {
    const at = shown.findIndex((tab) => tab.id === active);
    const next = event.key === 'ArrowRight' ? at + 1 : event.key === 'ArrowLeft' ? at - 1 : event.key === 'Home' ? 0 : event.key === 'End' ? shown.length - 1 : null;
    if (next === null) return;
    event.preventDefault();
    const target = shown[(next + shown.length) % shown.length];
    if (target === undefined) return;
    setChosen(target.id);
    document.getElementById(`${base}-tab-${target.id}`)?.focus();
  }

  return (
    <div>
      <div role="tablist" aria-label={label} className="tablist" onKeyDown={move}>
        {shown.map((tab) => (
          <button key={tab.id} type="button" role="tab" id={`${base}-tab-${tab.id}`} aria-controls={`${base}-panel-${tab.id}`}
            aria-selected={tab.id === active} tabIndex={tab.id === active ? 0 : -1} onClick={() => setChosen(tab.id)}>{tab.label}</button>
        ))}
      </div>
      {tabs.map((tab) => (
        <div key={tab.id} role="tabpanel" id={`${base}-panel-${tab.id}`} aria-labelledby={`${base}-tab-${tab.id}`} hidden={tab.id !== active} className="tabpanel">
          {tab.content}
        </div>
      ))}
    </div>
  );
}
