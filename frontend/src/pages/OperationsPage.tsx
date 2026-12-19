import { useEffect, useRef, useState } from 'react';
import type { ProblemInfo } from '../api/problem.ts';
import { readOperations, type OperationsLevel, type OperationsReport } from '../api/product.ts';
import { useBrand } from '../brand/BrandProvider.tsx';
import { PageHead } from '../app/ui.tsx';
import { formatBytes, formatDateTime } from '../i18n/format.ts';
import { useI18n } from '../i18n/I18nProvider.tsx';
import type { MessageKey } from '../i18n/index.ts';
import { LoadingView, ProblemView } from '../states/StateViews.tsx';

export const OPERATIONS_RIGHT = 'operations.read';

// The state of the installation for the operation (TASK-133, DEC-163): version and schema, database, file store, background
// jobs, replies to customers, mailboxes and the age of the newest backup point. Counts, times and levels only; every level is
// written out, so the page does not rely on a colour. A section the server could not read is shown as such.
export function OperationsPage() {
  const { t, language } = useI18n();
  const { api } = useBrand();
  const [report, setReport] = useState<OperationsReport | null>(null);
  const [problem, setProblem] = useState<ProblemInfo | null>(null);
  const [busy, setBusy] = useState(false);
  // Every request counts up its own number; only the answer of the request started last is shown, as on the jobs page.
  const request = useRef(0);

  async function load() {
    const mine = ++request.current;
    setBusy(true);
    const result = await readOperations(api);
    if (mine !== request.current) return;
    setBusy(false);
    if (result.kind !== 'ok') return setProblem(result.problem);
    setProblem(null);
    setReport(result.data.value);
  }

  useEffect(() => {
    void load();
    return () => { request.current += 1; };
  }, [api]);

  const level = (value: OperationsLevel) => (
    <strong className="operations-level" data-level={value}>{t(`operations.level.${value}` as MessageKey)}</strong>
  );
  const minutes = (seconds: number) => Math.floor(seconds / 60);
  const refusing = report !== null && report.fileStore.percentUsed >= report.fileStore.refuseFromPercent;

  return (
    <>
      <PageHead title={t('operations.title')} intro={t('operations.intro')}>
        <button type="button" className="secondary" disabled={busy} onClick={() => void load()}>{t('operations.refresh')}</button>
      </PageHead>
      {problem !== null && <ProblemView problem={problem} onAction={() => void load()} actionLabel="states.retry" />}
      {problem === null && report === null && <LoadingView />}
      {report !== null && (
        <div data-testid="operations-report">
          <p role="status" className={report.status === 'ok' ? 'success' : 'mode-notice'} data-testid="operations-status" data-level={report.status}>
            {t(`operations.overall.${report.status}` as MessageKey)}
          </p>
          <p className="hint">{t('operations.checked', { date: formatDateTime(report.checkedAt, language) })}</p>
          <div className="operations-grid">
            <section className="panel" aria-labelledby="operations-version" data-testid="operations-version">
              <h2 id="operations-version">{t('operations.version')}</h2>
              <p>{t('operations.versionIs', { version: report.version })}</p>
              {report.revision !== undefined && report.revision !== '' && <p className="hint">{t('operations.revision', { revision: report.revision })}</p>}
              <p>{report.schemaVersion !== undefined ? t('operations.schema', { schema: report.schemaVersion }) : t('operations.schemaUnknown')}</p>
            </section>

            <section className="panel" aria-labelledby="operations-database" data-testid="operations-database" data-level={report.database.status}>
              <h2 id="operations-database">{t('operations.database')}</h2>
              <p>{level(report.database.status)}</p>
              <p className="hint">{t(report.database.status === 'ok' ? 'operations.database.ok' : 'operations.database.critical')}</p>
            </section>

            <section className="panel" aria-labelledby="operations-files" data-testid="operations-files" data-level={report.fileStore.status}>
              <h2 id="operations-files">{t('operations.files')}</h2>
              <p>{level(report.fileStore.status)}</p>
              {report.fileStore.readable ? (
                <>
                  <p>{t('operations.files.used', { percent: report.fileStore.percentUsed, used: formatBytes(report.fileStore.usedBytes, language), free: formatBytes(report.fileStore.availableBytes, language) })}</p>
                  <meter min={0} max={100} value={report.fileStore.percentUsed} low={report.fileStore.warningFromPercent - 1} high={report.fileStore.criticalFromPercent - 1}
                    optimum={0} aria-label={t('operations.files')}>{report.fileStore.percentUsed}%</meter>
                  <p className="hint">{t('operations.files.limits', { warning: report.fileStore.warningFromPercent, critical: report.fileStore.criticalFromPercent, refuse: report.fileStore.refuseFromPercent })}</p>
                  {refusing && <p className="mode-notice" data-testid="operations-files-refused">{t('operations.files.refused')}</p>}
                </>
              ) : <p className="hint">{t('operations.files.unreadable')}</p>}
            </section>

            <section className="panel" aria-labelledby="operations-jobs" data-testid="operations-jobs" data-level={report.jobs?.status ?? 'unknown'}>
              <h2 id="operations-jobs">{t('operations.jobs')}</h2>
              {report.jobs === undefined ? <p className="hint">{t('operations.unavailable')}</p> : (
                <>
                  <p>{level(report.jobs.status)}</p>
                  <p>{t('operations.jobs.counts', { queued: report.jobs.queued, running: report.jobs.running })}</p>
                  <p>{t('operations.jobs.failed', { recent: report.jobs.failedRecently, kept: report.jobs.failedRetained })}</p>
                  <p className="hint">{t('operations.jobs.workers', { count: report.jobs.activeWorkers })}</p>
                  {report.jobs.backlog && <p className="mode-notice">{t('operations.jobs.backlog')}</p>}
                  {report.jobs.oldestDueSeconds !== undefined && report.jobs.oldestDueSeconds >= 60 && (
                    <p className="hint">{t('operations.jobs.oldest', { minutes: minutes(report.jobs.oldestDueSeconds) })}</p>
                  )}
                </>
              )}
            </section>

            <section className="panel" aria-labelledby="operations-replies" data-testid="operations-replies" data-level={report.mailReplies?.status ?? 'unknown'}>
              <h2 id="operations-replies">{t('operations.replies')}</h2>
              {report.mailReplies === undefined ? <p className="hint">{t('operations.unavailable')}</p> : (
                <>
                  <p>{level(report.mailReplies.status)}</p>
                  <p>{t('operations.replies.counts', { pending: report.mailReplies.pending, failed: report.mailReplies.failed, uncertain: report.mailReplies.uncertain })}</p>
                  {report.mailReplies.failed + report.mailReplies.uncertain > 0 && <p className="hint">{t('operations.replies.decide')}</p>}
                </>
              )}
            </section>

            <section className="panel" aria-labelledby="operations-backup" data-testid="operations-backup" data-level={report.backup?.status ?? 'unknown'}>
              <h2 id="operations-backup">{t('operations.backup')}</h2>
              {report.backup === undefined ? <p className="hint">{t('operations.unavailable')}</p> : (
                <>
                  <p>{level(report.backup.status)}</p>
                  {report.backup.reported && report.backup.ageSeconds !== undefined && report.backup.databaseTime !== undefined ? (
                    <>
                      <p>{t('operations.backup.age', { minutes: minutes(report.backup.ageSeconds) })}</p>
                      <p className="hint">{t('operations.backup.point', { point: report.backup.point ?? '', date: formatDateTime(report.backup.databaseTime, language) })}</p>
                    </>
                  ) : <p>{t('operations.backup.none')}</p>}
                  <p className="hint">{t('operations.backup.limits', { warning: minutes(report.backup.warningAfterSeconds), critical: minutes(report.backup.criticalAfterSeconds) })}</p>
                </>
              )}
            </section>
          </div>

          <section className="panel" aria-labelledby="operations-mailboxes" data-testid="operations-mailboxes" data-level={report.mailboxes?.status ?? 'unknown'}>
            <h2 id="operations-mailboxes">{t('operations.mailboxes')}</h2>
            {report.mailboxes === undefined ? <p className="hint">{t('operations.unavailable')}</p> : (
              <>
                <p>{level(report.mailboxes.status)} {t('operations.mailboxes.counts', { total: report.mailboxes.total, enabled: report.mailboxes.enabled, stale: report.mailboxes.stale })}</p>
                {report.mailboxes.items === undefined || report.mailboxes.items.length === 0 ? <p className="hint">{t('operations.mailboxes.none')}</p> : (
                  <div className="table-scroll">
                    <table data-testid="operations-mailbox-table">
                      <thead>
                        <tr>
                          <th scope="col">{t('operations.mailboxes.name')}</th><th scope="col">{t('operations.mailboxes.state')}</th>
                          <th scope="col">{t('operations.mailboxes.lastSuccess')}</th><th scope="col">{t('operations.mailboxes.error')}</th>
                        </tr>
                      </thead>
                      <tbody>
                        {report.mailboxes.items.map((mailbox, index) => (
                          <tr key={index} data-level={mailbox.status}>
                            <td>{mailbox.name}</td>
                            <td>{mailbox.enabled ? level(mailbox.status) : t('operations.mailboxes.off')}</td>
                            <td>{mailbox.succeededAt === undefined ? t('operations.mailboxes.never') : formatDateTime(mailbox.succeededAt, language)}</td>
                            <td>{mailbox.errorCode === undefined ? '' : <code>{mailbox.errorCode}</code>}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </>
            )}
          </section>

          <p className="hint" data-testid="operations-monitoring">{t(report.monitoringConfigured === true ? 'operations.monitoring.on' : 'operations.monitoring.off')}</p>
        </div>
      )}
    </>
  );
}
