import { useEffect, useId, useLayoutEffect, useRef, useState, type KeyboardEvent } from 'react';
import { createPortal } from 'react-dom';

export type MenuItem = {
  readonly key: string;
  readonly label: string;
  readonly destructive?: boolean;
  readonly onSelect: () => void;
};

// The actions of one row behind one button (TASK-180). Enter, Space and the arrow keys open it, the arrows move, Home and End
// jump, Escape closes and returns to the button. The list lies above the page, so a scrolling table cannot cut it off.
export function RowMenu({ label, items }: { readonly label: string; readonly items: readonly MenuItem[] }) {
  const [open, setOpen] = useState<'first' | 'last' | null>(null);
  const trigger = useRef<HTMLButtonElement>(null);
  const list = useRef<HTMLDivElement>(null);
  const listId = useId();

  const entries = () => Array.from(list.current?.querySelectorAll('[role="menuitem"]') ?? []) as HTMLElement[];
  function close(focusTrigger: boolean) {
    setOpen(null);
    if (focusTrigger) trigger.current?.focus();
  }

  useLayoutEffect(() => {
    if (open === null || list.current === null || trigger.current === null) return;
    const button = trigger.current.getBoundingClientRect();
    const menu = list.current;
    const height = menu.offsetHeight;
    const below = button.bottom + 4;
    menu.style.top = `${below + height <= window.innerHeight - 8 ? below : Math.max(8, button.top - 4 - height)}px`;
    menu.style.left = `${Math.max(8, Math.min(button.right - menu.offsetWidth, window.innerWidth - menu.offsetWidth - 8))}px`;
    menu.style.visibility = 'visible';
    const all = entries();
    (open === 'first' ? all[0] : all[all.length - 1])?.focus({ preventScroll: true });
  }, [open]);

  useEffect(() => {
    if (open === null) return;
    const outside = (event: Event) => {
      const target = event.target as Node;
      if (!list.current?.contains(target) && !trigger.current?.contains(target)) setOpen(null);
    };
    // The list does not move with the page, so it closes when the page or the table under it moves.
    // A scroll that did not move the button, reported late or of another part of the page, leaves it open.
    const at = trigger.current?.getBoundingClientRect();
    const moved = () => {
      const now = trigger.current?.getBoundingClientRect();
      if (at === undefined || now === undefined || Math.abs(now.top - at.top) > 1 || Math.abs(now.left - at.left) > 1) setOpen(null);
    };
    document.addEventListener('pointerdown', outside);
    window.addEventListener('scroll', moved, true);
    window.addEventListener('resize', moved);
    return () => {
      document.removeEventListener('pointerdown', outside);
      window.removeEventListener('scroll', moved, true);
      window.removeEventListener('resize', moved);
    };
  }, [open]);

  function onKey(event: KeyboardEvent) {
    const all = entries();
    const at = all.indexOf(document.activeElement as HTMLElement);
    const move = (next: number) => {
      event.preventDefault();
      all[(next + all.length) % all.length]?.focus();
    };
    if (event.key === 'ArrowDown') move(at + 1);
    else if (event.key === 'ArrowUp') move(at - 1);
    else if (event.key === 'Home') move(0);
    else if (event.key === 'End') move(all.length - 1);
    else if (event.key === 'Escape') {
      event.preventDefault();
      close(true);
    } else if (event.key === 'Tab') close(true); // the browser then moves on from the button
  }

  return (
    <>
      <button ref={trigger} type="button" className="menu-trigger" aria-label={label} title={label} aria-haspopup="menu"
        aria-expanded={open !== null} aria-controls={open !== null ? listId : undefined}
        onClick={() => setOpen(open === null ? 'first' : null)}
        onKeyDown={(event) => {
          if (event.key !== 'ArrowDown' && event.key !== 'ArrowUp') return;
          event.preventDefault();
          setOpen(event.key === 'ArrowDown' ? 'first' : 'last');
        }}>
        <span aria-hidden="true">⋯</span>
      </button>
      {open !== null && createPortal(
        <div ref={list} id={listId} role="menu" aria-label={label} className="menu" style={{ visibility: 'hidden' }} onKeyDown={onKey}>
          {items.map((item) => (
            <button key={item.key} type="button" role="menuitem" tabIndex={-1} className={item.destructive ? 'destructive' : undefined}
              onClick={() => {
                close(true); // back to the button first, so a dialog the action opens returns there
                item.onSelect();
              }}>
              {item.label}
            </button>
          ))}
        </div>, document.body)}
    </>
  );
}
