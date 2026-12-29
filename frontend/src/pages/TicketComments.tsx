import { useEffect, useState, type FormEvent } from 'react';
import {
  addTicketComment, editTicketComment, listTicketCommentRevisions, listTicketComments, retractTicketComment, type Project, type Ticket, type TicketComment,
} from '../api/product.ts';
import { useLoad } from '../app/hooks.ts';
import { useAccountName } from '../app/session.tsx';
import { EmptyText, LoadedView, NoticeView, TextField, useProblemText, type Notice } from '../app/ui.tsx';
import { useBrand } from '../brand/BrandProvider.tsx';
import { formatDateTime } from '../i18n/format.ts';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { strip } from './visibleText.ts';

// The answer of every change of a note.
type NoteAnswer = ReturnType<typeof addTicketComment>;

const MAX_LENGTH = 20_000;

const PROBLEMS: Readonly<Record<string, MessageKey>> = {
  'request.invalid': 'comments.error.empty',
  'auth.forbidden': 'comments.error.forbidden',
  'comments.not_author': 'comments.error.notAuthor',
  'comments.version_conflict': 'comments.error.conflict',
  'comments.retracted': 'comments.error.retracted',
  'comments.not_found': 'comments.error.gone',
  'comments.busy': 'comments.error.busy',
};

const KIND: Readonly<Record<'created' | 'edited' | 'retracted', MessageKey>> = {
  created: 'comments.kind.created', edited: 'comments.kind.edited', retracted: 'comments.kind.retracted',
};

// The internal notes of one ticket (TASK-192). A note is only ever for staff: the portal and the mail replies are the customer
// channel and are not shown here. The section appears only for a person who may read the field `comments`; the server
// decides, so a refused read hides the section. Writing, changing and retracting follow the rules the server names in its answer.
export function TicketComments({ project, ticket, round, onChanged, onAvailable }: {
  readonly project: Project;
  readonly ticket: Ticket;
  readonly round: number;
  // The history shows every note action, so it is read again after each change.
  readonly onChanged: () => void;
  // Tells the ticket page whether the person may see notes at all, so it can leave out the tab.
  readonly onAvailable?: (available: boolean) => void;
}) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const name = useAccountName();
  const text = useProblemText();
  const [notes, reload] = useLoad(() => listTicketComments(api, project.id, ticket.number), [api, project.id, ticket.number, round]);
  const [notice, setNotice] = useState<Notice | null>(null);
  const [draft, setDraft] = useState('');
  const [draftError, setDraftError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  // The note being changed with its text, the note about to be retracted and the notes whose versions are shown.
  const [editing, setEditing] = useState<{ readonly id: string; readonly text: string } | null>(null);
  const [retracting, setRetracting] = useState<string | null>(null);
  const [showing, setShowing] = useState<ReadonlySet<string>>(new Set());

  const hidden = notes.state === 'problem' && (notes.problem.status === 403 || notes.problem.status === 404);
  const available = notes.state === 'loading' ? null : !hidden;
  useEffect(() => {
    if (available !== null) onAvailable?.(available);
  }, [available]);
  if (hidden) return null;

  const problemText = (problem: Parameters<typeof text>[0]) => text(problem, PROBLEMS);

  // A refused change reads the notes again, because rights or the note itself changed; typed text stays where it is.
  async function run(call: () => NoteAnswer, success: MessageKey, done: () => void) {
    setBusy(true);
    setNotice(null);
    const result = await call();
    setBusy(false);
    if (result.kind !== 'ok') {
      reload();
      return setNotice({ kind: 'info', text: problemText(result.problem) });
    }
    done();
    setNotice({ kind: 'success', text: t(success) });
    reload();
    onChanged();
  }

  function add(event: FormEvent) {
    event.preventDefault();
    if (strip(draft) === '') return setDraftError(t('comments.error.empty'));
    setDraftError(null);
    void run(() => addTicketComment(api, project.id, ticket.number, draft), 'comments.added', () => setDraft(''));
  }

  function save(note: TicketComment) {
    if (editing === null) return;
    if (strip(editing.text) === '') return setNotice({ kind: 'info', text: t('comments.error.empty') });
    if (strip(editing.text.replace(/\r\n/g, '\n')) === note.body) {
      setEditing(null);
      return setNotice({ kind: 'info', text: t('comments.unchanged') });
    }
    void run(() => editTicketComment(api, project.id, ticket.number, note.id, note.version, editing.text), 'comments.saved', () => setEditing(null));
  }

  function toggleVersions(id: string) {
    setShowing((current) => {
      const next = new Set(current);
      if (!next.delete(id)) next.add(id);
      return next;
    });
  }

  const date = (value: string) => formatDateTime(value, language);

  return (
    <section aria-labelledby="ticket-notes" className="panel" data-testid="ticket-notes">
      <h2 id="ticket-notes">{t('comments.title')}</h2>
      <p className="hint" data-testid="notes-audience">{t('comments.hint')}</p>
      <NoticeView notice={notice} />
      <LoadedView loaded={notes} retry={reload}>
        {({ comments, writable }) => (
          <>
            {comments.length === 0 ? <EmptyText text={t('comments.empty')} /> : (
              <ul className="list notes" data-testid="notes-list">
                {comments.map((note) => (
                  <li key={note.id} data-testid="note" data-note={note.id} data-retracted={note.retracted || undefined}>
                    <p className="hint">
                      {t('comments.meta', { by: name(note.authorId), date: date(note.createdAt) })}
                      {note.edited && <span className="badge" data-testid="note-edited"> {t('comments.edited')}</span>}
                      {note.retracted && <span className="badge" data-testid="note-retracted"> {t('comments.retractedBadge')}</span>}
                    </p>
                    {note.retracted
                      ? <p className="hint" data-testid="note-retracted-text">{t('comments.retractedText', { by: name(note.retractedBy ?? note.authorId), date: date(note.retractedAt ?? note.updatedAt) })}</p>
                      : editing?.id === note.id
                        ? (
                          <form className="stack" onSubmit={(event) => {
                            event.preventDefault();
                            save(note);
                          }}>
                            <TextField label={t('comments.editLabel')} value={editing.text} onChange={(value) => setEditing({ id: note.id, text: value })}
                              multiline maxLength={MAX_LENGTH} />
                            <div className="actions">
                              <button type="submit" disabled={busy} data-testid="note-save">{t('comments.save')}</button>
                              <button type="button" className="secondary" disabled={busy} onClick={() => setEditing(null)}>{t('comments.cancel')}</button>
                            </div>
                          </form>
                        )
                        : <p className="note-body" data-testid="note-body" style={{ whiteSpace: 'pre-wrap' }}>{note.body}</p>}
                    {note.changeable && !note.retracted && editing?.id !== note.id && retracting !== note.id && (
                      <p className="actions">
                        <button type="button" className="secondary" disabled={busy} data-testid="note-edit" onClick={() => setEditing({ id: note.id, text: note.body ?? '' })}>
                          {t('comments.edit')}
                        </button>
                        <button type="button" className="secondary" disabled={busy} data-testid="note-retract" onClick={() => setRetracting(note.id)}>
                          {t('comments.retract')}
                        </button>
                      </p>
                    )}
                    {retracting === note.id && (
                      <span role="group" aria-label={t('comments.retractAsk')} className="inline-form" data-testid="note-retract-ask">
                        <span className="hint">{t('comments.retractHint')}</span>
                        <button type="button" disabled={busy} data-testid="note-retract-confirm"
                          onClick={() => void run(() => retractTicketComment(api, project.id, ticket.number, note.id, note.version), 'comments.retracted', () => setRetracting(null))}>
                          {t('comments.retractConfirm')}
                        </button>
                        <button type="button" className="secondary" onClick={() => setRetracting(null)}>{t('comments.cancel')}</button>
                      </span>
                    )}
                    {(note.edited || note.retracted) && (
                      <>
                        <p>
                          <button type="button" className="link-button" data-testid="note-versions" aria-expanded={showing.has(note.id)} onClick={() => toggleVersions(note.id)}>
                            {t(showing.has(note.id) ? 'comments.versionsHide' : 'comments.versions')}
                          </button>
                        </p>
                        {showing.has(note.id) && <NoteVersions projectId={project.id} number={ticket.number} note={note} round={round} />}
                      </>
                    )}
                  </li>
                ))}
              </ul>
            )}
            {writable && (
              <form className="stack" onSubmit={add} data-testid="note-form">
                <TextField label={t('comments.new')} value={draft} onChange={setDraft} multiline maxLength={MAX_LENGTH} hint={t('comments.newHint')} error={draftError} />
                <div className="actions"><button type="submit" disabled={busy} data-testid="note-add">{t('comments.add')}</button></div>
              </form>
            )}
          </>
        )}
      </LoadedView>
    </section>
  );
}

// All versions of one note, oldest first. Read when opened and again after a change of the note.
function NoteVersions({ projectId, number, note, round }: { readonly projectId: string; readonly number: number; readonly note: TicketComment; readonly round: number }) {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const name = useAccountName();
  const [revisions, reload] = useLoad(() => listTicketCommentRevisions(api, projectId, number, note.id), [api, projectId, number, note.id, note.version, round]);
  return (
    <div data-testid="note-revisions">
      <h3>{t('comments.versionsTitle')}</h3>
      <LoadedView loaded={revisions} retry={reload}>
        {(items) => (
          <ol className="history">
            {items.map((item) => (
              <li key={item.revision} data-testid="note-revision">
                <p className="hint">{t('comments.revision', { revision: item.revision, kind: t(KIND[item.kind]), by: name(item.actorId), date: formatDateTime(item.occurredAt, language) })}</p>
                <p style={{ whiteSpace: 'pre-wrap' }}>{item.body}</p>
              </li>
            ))}
          </ol>
        )}
      </LoadedView>
    </div>
  );
}
