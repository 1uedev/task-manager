import { useEffect, useId, useRef, useState, type ReactNode } from 'react';
import { useI18n } from '../i18n/I18nProvider.tsx';

// A modal dialog on the native dialog element (TASK-180): the page behind it is inert, Escape cancels, and closing puts the
// focus back to the control that opened it.
export function Modal({ title, describedBy, onCancel, children, testId }: {
  readonly title: string;
  readonly describedBy?: string;
  readonly onCancel: () => void;
  readonly children: ReactNode;
  readonly testId?: string | undefined;
}) {
  const dialog = useRef<HTMLDialogElement>(null);
  const titleId = useId();
  const cancel = useRef(onCancel);
  cancel.current = onCancel;
  useEffect(() => {
    const element = dialog.current;
    if (element === null) return;
    const opener = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    element.showModal();
    // The first field or, in a question, the button that changes nothing.
    element.querySelector<HTMLElement>('[data-autofocus]')?.focus();
    // Escape asks to cancel; the page decides, so React stays in charge of whether the dialog is shown.
    const onEscape = (event: Event) => {
      event.preventDefault();
      cancel.current();
    };
    // Escape is taken on the key itself: after several presses without another action the browser closes a dialog without
    // asking `cancel`, which left the page believing it was open (review of waves 2 and 3, H2). `cancel` stays for other ways out.
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onEscape(event);
    };
    element.addEventListener('keydown', onKey);
    element.addEventListener('cancel', onEscape);
    return () => {
      element.removeEventListener('keydown', onKey);
      element.removeEventListener('cancel', onEscape);
      element.close();
      if (opener?.isConnected) opener.focus();
    };
  }, []);
  return (
    <dialog ref={dialog} className="modal" aria-labelledby={titleId} aria-describedby={describedBy} data-testid={testId}>
      <h2 id={titleId}>{title}</h2>
      {children}
    </dialog>
  );
}

// What a form in a dialog tells it: whether something was typed and whether it is being sent.
export interface FormState {
  readonly dirty: boolean;
  readonly busy: boolean;
}

// A form that creates something, in a dialog (TASK-190). Escape and cancelling ask before typed input is dropped, and do
// nothing while the input is being sent.
export function FormDialog({ title, testId, discardText, onClose, children }: {
  readonly title: string;
  readonly testId?: string;
  readonly discardText: string;
  readonly onClose: () => void;
  readonly children: (report: (state: FormState) => void, cancel: () => void) => ReactNode;
}) {
  const { t } = useI18n();
  const [asking, setAsking] = useState(false);
  const form = useRef<FormState>({ dirty: false, busy: false });
  const cancel = () => {
    if (form.current.busy) return;
    if (form.current.dirty) setAsking(true);
    else onClose();
  };
  return (
    <>
      <Modal title={title} onCancel={cancel} testId={testId}>
        {children((state) => { form.current = state; }, cancel)}
      </Modal>
      {asking && (
        <ConfirmDialog title={t('dialog.discard.title')} confirmLabel={t('dialog.discard.confirm')} destructive onConfirm={onClose} onCancel={() => setAsking(false)}>
          <p>{discardText}</p>
        </ConfirmDialog>
      )}
    </>
  );
}

// The question before a step: what it is about, what follows, and two labelled buttons.
export function ConfirmDialog({ title, children, confirmLabel, destructive = false, onConfirm, onCancel }: {
  readonly title: string;
  readonly children: ReactNode;
  readonly confirmLabel: string;
  readonly destructive?: boolean;
  readonly onConfirm: () => void;
  readonly onCancel: () => void;
}) {
  const { t } = useI18n();
  const text = useId();
  return (
    <Modal title={title} describedBy={text} onCancel={onCancel} testId="confirm-dialog">
      <div id={text} className="modal-text">{children}</div>
      <p className="modal-actions">
        <button type="button" className="secondary" data-autofocus onClick={onCancel}>{t('dialog.cancel')}</button>
        <button type="button" className={destructive ? 'destructive' : undefined} onClick={onConfirm}>{confirmLabel}</button>
      </p>
    </Modal>
  );
}
