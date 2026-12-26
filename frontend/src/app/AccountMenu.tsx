import { useEffect, useRef, useState, type ReactNode } from 'react';
import { useI18n } from '../i18n/I18nProvider.tsx';
import { LogoutIcon, UserIcon } from './Icons.tsx';
import { useSession } from './session.tsx';

// Name, language, display and logout behind one button at the top right (TASK-187). The panel holds a select and buttons, so
// it is a disclosure and not a menu: Tab moves through it, Escape closes it and returns to the button, and a click or the
// focus elsewhere closes it.
export function AccountMenu({ who, children }: { readonly who: string; readonly children: ReactNode }) {
  const { t } = useI18n();
  const { signOut } = useSession();
  const [open, setOpen] = useState(false);
  const root = useRef<HTMLDivElement>(null);
  const trigger = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (!open) return;
    const outside = (event: Event) => {
      if (!root.current?.contains(event.target as Node)) setOpen(false);
    };
    document.addEventListener('pointerdown', outside);
    document.addEventListener('focusin', outside);
    return () => {
      document.removeEventListener('pointerdown', outside);
      document.removeEventListener('focusin', outside);
    };
  }, [open]);

  return (
    <div className="account" ref={root} onKeyDown={(event) => {
      if (event.key !== 'Escape' || !open) return;
      event.preventDefault();
      setOpen(false);
      trigger.current?.focus();
    }}>
      <button ref={trigger} type="button" className="link-button account-trigger" aria-expanded={open} aria-controls="account-panel"
        onClick={() => setOpen(!open)}>
        <UserIcon />
        <span className="visually-hidden">{`${t('account.menu')}: `}</span>
        <span className="account-name" data-testid="who">{who}</span>
      </button>
      <div id="account-panel" className="account-panel" role="group" aria-label={t('account.menu')} hidden={!open}>
        {children}
        <button type="button" className="link-button logout" onClick={() => void signOut()}><LogoutIcon />{t('session.logout')}</button>
      </div>
    </div>
  );
}
