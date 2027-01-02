import { guarded, INVALID_RESPONSE, parseSession, type Outcome, type ServerApi, type SessionState } from './client.ts';
import type { components as AppearanceTypes } from './generated/appearance';
import type { components as FileTypes } from './generated/files';
import type { components as AiTypes } from './generated/ai';
import type { components as AssistTypes } from './generated/assist';
import type { components as GitTypes } from './generated/git';
import type { components as HelpdeskTypes } from './generated/helpdesk';
import type { components as IdentityTypes } from './generated/identity';
import type { components as JobTypes } from './generated/jobs';
import type { components as NotificationTypes } from './generated/notifications';
import type { components as OperationsTypes } from './generated/operations';
import type { components as PermissionTypes } from './generated/permissions';
import type { components as PortalTypes } from './generated/portal';
import type { components as ProjectTypes } from './generated/projects';
import type { components as SearchTypes } from './generated/search';
import type { components as SlaTypes } from './generated/sla';
import type { components as TagTypes } from './generated/tags';
import type { components as TicketTypes, operations as TicketOperations } from './generated/tickets';
import type { components as TimeTypes } from './generated/time';
import type { components as CommentTypes } from './generated/comments';
import type { components as WikiTypes } from './generated/wiki';
import type { components as RequirementTypes } from './generated/requirements';
import type { components as RelationTypes } from './generated/relations';
import { readProblem, type ProblemInfo } from './problem.ts';
import { strip } from '../pages/visibleText.ts';

// The product API of TASK-030. Types come from the published contracts; every answer is checked again at runtime for
// the fields the interface relies on, so a server that breaks the contract yields a problem instead of a broken page.

export type Account = IdentityTypes['schemas']['Account'];
export type IssuedAccount = IdentityTypes['schemas']['IssuedAccount'];
export type DirectoryEntry = IdentityTypes['schemas']['DirectoryEntry'];
export type AccountAuditEntry = IdentityTypes['schemas']['AuditEntry'];
export type LdapSettings = IdentityTypes['schemas']['LdapSettings'];
export type LdapSettingsRequest = IdentityTypes['schemas']['LdapSettingsRequest'];
export type LdapTestResult = IdentityTypes['schemas']['LdapTestResult'];
export type ProjectSummary = ProjectTypes['schemas']['ProjectSummary'];
export type Project = ProjectTypes['schemas']['Project'];
export type Configuration = ProjectTypes['schemas']['Configuration'];
export type Member = ProjectTypes['schemas']['Member'];
export type ConfigurationDraft = ProjectTypes['schemas']['Draft'];
export type ConfigurationUsage = ProjectTypes['schemas']['Usage'];
export type Ticket = TicketTypes['schemas']['Ticket'];
export type TicketListItem = TicketTypes['schemas']['TicketListItem'];
export type WorkItem = TicketTypes['schemas']['WorkItem'];
export interface TicketWork {
  readonly assigned: readonly WorkItem[];
  readonly atRisk: readonly WorkItem[];
}
export type HistoryEntry = TicketTypes['schemas']['HistoryEntry'];
export type Tag = TagTypes['schemas']['Tag'];
export type TagColor = TagTypes['schemas']['Color'];
export type TagUsage = TagTypes['schemas']['Usage'];
export type TagMergePreview = TagTypes['schemas']['MergePreview'];
export type TagSuggestions = TagTypes['schemas']['Suggestions'];
export type TagVisibility = TagTypes['schemas']['Visibility'];
export type PortalTag = TagTypes['schemas']['PortalTag'];
export type PortalTicketTags = TagTypes['schemas']['PortalTicketTags'];
export type PortalTagSuggestions = TagTypes['schemas']['PortalSuggestions'];
export type Attachment = FileTypes['schemas']['Attachment'];
export type TicketHit = SearchTypes['schemas']['TicketHit'];
export type ProjectHit = SearchTypes['schemas']['ProjectHit'];
export type WikiHit = SearchTypes['schemas']['WikiHit'];
export type SearchMark = SearchTypes['schemas']['Mark'];
export type RequirementHit = SearchTypes['schemas']['RequirementHit'];
export type Group = PermissionTypes['schemas']['Group'];
export type GroupDetail = PermissionTypes['schemas']['GroupDetail'];
export type Catalog = PermissionTypes['schemas']['Catalog'];
export type AuditEntry = PermissionTypes['schemas']['AuditEntry'];
export type ProjectRights = PermissionTypes['schemas']['ProjectRights'];
export type ProjectGroup = PermissionTypes['schemas']['ProjectGroup'];
export type Job = JobTypes['schemas']['Job'];
export type JobState = JobTypes['schemas']['JobState'];
export type JobSummary = JobTypes['schemas']['JobSummary'];
export type NotificationSettings = NotificationTypes['schemas']['NotificationSettings'];
export type NotificationSettingsRequest = NotificationTypes['schemas']['NotificationSettingsRequest'];
export type NotificationItem = NotificationTypes['schemas']['NotificationItem'];
export type OperationsReport = OperationsTypes['schemas']['StatusReport'];
export type OperationsLevel = OperationsTypes['schemas']['Level'];
export type OperationsMailbox = OperationsTypes['schemas']['Mailbox'];
export type HelpdeskStatus = HelpdeskTypes['schemas']['HelpdeskStatus'];
export type Customer = HelpdeskTypes['schemas']['Customer'];
export type Contact = HelpdeskTypes['schemas']['Contact'];
export type ContactLanguage = HelpdeskTypes['schemas']['ContactLanguage'];
export type ReplyMail = HelpdeskTypes['schemas']['MailPreview'];
export type MailTemplate = AppearanceTypes['schemas']['MailTemplate'];
export type MailTexts = AppearanceTypes['schemas']['MailTexts'];
export type MailPreview = AppearanceTypes['schemas']['MailPreview'];
export type Mailbox = HelpdeskTypes['schemas']['Mailbox'];
export type MailboxRequest = HelpdeskTypes['schemas']['MailboxRequest'];
export type MailboxTest = HelpdeskTypes['schemas']['MailboxTest'];
export type MailMessage = HelpdeskTypes['schemas']['Message'];
export type MessageState = HelpdeskTypes['schemas']['MessageState'];
export type InboxSummary = HelpdeskTypes['schemas']['InboxSummary'];
export type Candidate = HelpdeskTypes['schemas']['Candidate'];
export type CreatedFromMail = HelpdeskTypes['schemas']['CreatedTicket'];
export type TicketHelpdesk = HelpdeskTypes['schemas']['TicketHelpdesk'];
export type CustomerOption = HelpdeskTypes['schemas']['CustomerOption'];
export type Reply = HelpdeskTypes['schemas']['Reply'];
export type ReplyForm = HelpdeskTypes['schemas']['ReplyForm'];
export type OpenReply = HelpdeskTypes['schemas']['OpenReply'];
export type NewAnswer = HelpdeskTypes['schemas']['NewAnswer'];
export type SeenAnswer = HelpdeskTypes['schemas']['SeenAnswer'];
export type SlaCalendar = SlaTypes['schemas']['Calendar'];
export type SlaCalendarRequest = SlaTypes['schemas']['CalendarRequest'];
export type SlaRule = SlaTypes['schemas']['Rule'];
export type SlaRuleRequest = SlaTypes['schemas']['RuleRequest'];
export type SlaBudgets = SlaTypes['schemas']['Budgets'];
export type SlaOptions = SlaTypes['schemas']['Options'];
export type SlaPriority = SlaTypes['schemas']['Priority'];
export type SlaClock = SlaTypes['schemas']['Clock'];
export type SlaCycle = SlaTypes['schemas']['Cycle'];
export type SlaStage = SlaTypes['schemas']['Stage'];
export type SlaReachedStage = SlaTypes['schemas']['ReachedStage'];
export type SlaEscalation = SlaTypes['schemas']['EscalationItem'];
export type TicketSla = SlaTypes['schemas']['TicketSla'];
export type TicketComment = CommentTypes['schemas']['Comment'];
export type TicketCommentList = CommentTypes['schemas']['CommentList'];
export type TicketCommentRevision = CommentTypes['schemas']['Revision'];
export type TimeProject = TimeTypes['schemas']['TimeProject'];
export type TimeEntry = TimeTypes['schemas']['Entry'];
export type TimeRevision = TimeTypes['schemas']['Revision'];
export type TimeEntryDetail = TimeTypes['schemas']['EntryDetail'];
export type TimeEntryList = TimeTypes['schemas']['EntryList'];
export type WikiProject = WikiTypes['schemas']['WikiProject'];
export type WikiTree = WikiTypes['schemas']['Tree'];
export type WikiTreeItem = WikiTypes['schemas']['TreeItem'];
export type WikiPage = WikiTypes['schemas']['Page'];
export type WikiHistory = WikiTypes['schemas']['History'];
export type WikiRevisionContent = WikiTypes['schemas']['RevisionContent'];
export type WikiImage = WikiTypes['schemas']['Image'];
export type WikiDocument = WikiTypes['schemas']['Document'];
export type PortalAccount = PortalTypes['schemas']['PortalAccount'];
export type IssuedPortalAccount = PortalTypes['schemas']['IssuedPortalAccount'];
export type PortalOption = PortalTypes['schemas']['Option'];
export interface PortalProject {
  readonly id: string;
  readonly key: string;
  readonly name: string;
  // The ticket types offered for new requests and every status with name and category (TASK-076).
  readonly ticketTypes: readonly { readonly key: string; readonly name: string }[];
  readonly statuses: readonly { readonly key: string; readonly name: string; readonly category: 'open' | 'in_progress' | 'done' }[];
}
export type PortalEntry = HelpdeskTypes['schemas']['ConversationEntry'];
export type PortalPost = HelpdeskTypes['schemas']['PortalPost'];
export type PortalFile = HelpdeskTypes['schemas']['PortalFile'];
export type AttachmentVisibility = FileTypes['schemas']['Visibility'];
export interface PortalActivity {
  readonly number: number;
  readonly lastActivityAt?: string | null;
  readonly lastSupportAt?: string | null;
  readonly seenAt?: string | null;
  readonly unread: boolean;
}
export interface PortalFilter {
  readonly status: string | null;
  readonly state: 'open' | 'done' | null;
  readonly q: string | null;
  // A tag the portal shows to the organization (TASK-077).
  readonly tag?: string | null;
}

export interface Versioned<T> {
  readonly value: T;
  // The representation version from the ETag header, sent back as If-Match; null when the endpoint has none.
  readonly etag: string | null;
}

export type Result<T> = Outcome<Versioned<T>>;

export interface LoginProblem extends ProblemInfo {
  readonly retryAfter: number | null;
  readonly violations: readonly string[];
}

interface Raw {
  readonly data?: unknown;
  readonly error?: unknown;
  readonly response: Response;
}

const record = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null && !Array.isArray(value);
const hasStrings = (value: unknown, ...keys: string[]) => record(value) && keys.every((key) => typeof value[key] === 'string');
const listOf = <T>(check: (item: unknown) => boolean) => (value: unknown): T[] | null =>
  Array.isArray(value) && value.every(check) ? (value as T[]) : null;
const one = <T>(check: (item: unknown) => boolean) => (value: unknown): T | null => (check(value) ? (value as T) : null);
const nothing = (): true => true;

export const isAccount = (v: unknown) => hasStrings(v, 'id', 'username', 'authKind') && typeof (v as Account).active === 'boolean';
export const isDirectoryEntry = (v: unknown) => hasStrings(v, 'id', 'username') && typeof (v as DirectoryEntry).active === 'boolean';
export const isProjectSummary = (v: unknown) => hasStrings(v, 'id', 'key', 'name') && typeof (v as ProjectSummary).manageable === 'boolean';
export const isProject = (v: unknown) => isProjectSummary(v) && record((v as Project).configuration)
  && Array.isArray((v as Project).configuration.statuses) && Array.isArray((v as Project).configuration.ticketTypes);
export const isMember = (v: unknown) => hasStrings(v, 'accountId');
export const isTicket = (v: unknown) => hasStrings(v, 'id', 'projectId', 'key') && typeof (v as Ticket).number === 'number'
  && typeof (v as Ticket).version === 'number' && record((v as Ticket).fields) && record((v as Ticket).customFields)
  && Array.isArray((v as Ticket).writableFields);
export const isHistoryEntry = (v: unknown) => record(v) && typeof v.version === 'number' && Array.isArray(v.changes);
export const isAttachment = (v: unknown) => hasStrings(v, 'id', 'name', 'sha256', 'uploadedAt', 'uploadedBy') && typeof (v as Attachment).size === 'number';
export const isTag = (v: unknown) => hasStrings(v, 'id', 'name', 'catalog') && typeof (v as Tag).archived === 'boolean';
const isSuggestions = (v: unknown) => record(v) && Array.isArray(v.items) && v.items.every(isTag) && typeof v.createCompany === 'boolean'
  && typeof v.createProject === 'boolean';
const isMergePreview = (v: unknown) => record(v) && isTag(v.source) && isTag(v.target) && record(v.usage);
export const isGroup = (v: unknown) => hasStrings(v, 'id', 'name');
export const isGroupDetail = (v: unknown) => isGroup(v) && Array.isArray((v as GroupDetail).members)
  && Array.isArray((v as GroupDetail).actions) && Array.isArray((v as GroupDetail).fields);
const isPage = (item: (v: unknown) => boolean) => (v: unknown) => record(v) && typeof v.total === 'number' && Array.isArray(v.items) && v.items.every(item);

async function run<T>(call: () => Promise<Raw>, parse: (value: unknown, headers: Headers) => T | null): Promise<Result<T>> {
  return guarded(async () => {
    const { data, error, response } = await call();
    if (!response.ok) {
      return { kind: 'problem', problem: readProblem(response.status, error, response.headers.get('X-Correlation-Id')) };
    }
    const value = parse(response.status === 204 ? undefined : data, response.headers);
    if (value === null) return { kind: 'problem', problem: INVALID_RESPONSE };
    return { kind: 'ok', data: { value, etag: response.headers.get('ETag') } };
  });
}

const ifMatch = (etag: string) => ({ header: { 'If-Match': etag } });

// ---------------------------------------------------------------- session

// Login and password change carry details the generic problem drops: the waiting time and the reasons of a policy.
async function sessionCall(call: () => Promise<Raw>): Promise<Outcome<SessionState> | { kind: 'refused'; problem: LoginProblem }> {
  try {
    const { data, error, response } = await call();
    if (!response.ok) {
      const base = readProblem(response.status, error, response.headers.get('X-Correlation-Id'));
      const retry = Number.parseInt(response.headers.get('Retry-After') ?? '', 10);
      const raw = record(error) && Array.isArray(error.violations) ? error.violations : [];
      return { kind: 'refused', problem: { ...base, retryAfter: Number.isFinite(retry) ? retry : null, violations: raw.filter((v): v is string => typeof v === 'string') } };
    }
    const session = parseSession(data);
    return session ? { kind: 'ok', data: session } : { kind: 'problem', problem: INVALID_RESPONSE };
  } catch (failure) {
    if (failure instanceof DOMException && failure.name === 'AbortError') throw failure;
    return { kind: 'problem', problem: { kind: 'network', status: null, code: null, correlationId: null } };
  }
}

export const login = (api: ServerApi, username: string, password: string) =>
  sessionCall(() => api.identity.POST('/session', { body: { username, password } }));

export const changePassword = (api: ServerApi, currentPassword: string, newPassword: string) =>
  sessionCall(() => api.identity.POST('/session/password', { body: { currentPassword, newPassword } }));

export const logout = (api: ServerApi) => run(() => api.identity.DELETE('/session'), nothing);

// ---------------------------------------------------------------- accounts and directory

export const listAccounts = (api: ServerApi) => run(() => api.identity.GET('/accounts'), listOf<Account>(isAccount));
export const createAccount = (api: ServerApi, username: string, displayName: string | null) =>
  run(() => api.identity.POST('/accounts', { body: { username, displayName } }),
    one<IssuedAccount>((v) => record(v) && isAccount(v.account) && typeof v.oneTimePassword === 'string'));
export const deactivateAccount = (api: ServerApi, id: string) =>
  run(() => api.identity.POST('/accounts/{accountId}/deactivate', { params: { path: { accountId: id } } }), one<Account>(isAccount));
export const reactivateAccount = (api: ServerApi, id: string) =>
  run(() => api.identity.POST('/accounts/{accountId}/reactivate', { params: { path: { accountId: id } } }), one<Account>(isAccount));
export const resetPassword = (api: ServerApi, id: string) =>
  run(() => api.identity.POST('/accounts/{accountId}/password-reset', { params: { path: { accountId: id } } }),
    one<IssuedAccount>((v) => record(v) && isAccount(v.account) && typeof v.oneTimePassword === 'string'));
export const convertAccountToLocal = (api: ServerApi, id: string) =>
  run(() => api.identity.POST('/accounts/{accountId}/convert-to-local', { params: { path: { accountId: id } } }),
    one<IssuedAccount>((v) => record(v) && isAccount(v.account) && typeof v.oneTimePassword === 'string'));
export const renameAccount = (api: ServerApi, id: string, displayName: string | null) =>
  run(() => api.identity.PUT('/accounts/{accountId}', { params: { path: { accountId: id } }, body: { displayName } }), one<Account>(isAccount));
export const clearLoginDelay = (api: ServerApi, id: string) =>
  run(() => api.identity.POST('/accounts/{accountId}/clear-login-delay', { params: { path: { accountId: id } } }), one<Account>(isAccount));
export const ACCOUNT_AUDIT_PAGE = 50;
// Newest first; the next page starts below the smallest identifier of the previous one (TASK-045).
export const readAccountAudit = (api: ServerApi, before: number | null) =>
  run(() => api.identity.GET('/accounts/audit', { params: { query: { limit: ACCOUNT_AUDIT_PAGE, ...(before === null ? {} : { before }) } } }),
    listOf<AccountAuditEntry>((v) => hasStrings(v, 'occurredAt', 'actor', 'event') && typeof (v as AccountAuditEntry).id === 'number'));

// The connection to the LDAP directory (TASK-046). The password of the search account is never part of a request or an answer.
const isLdapSettings = (v: unknown) => record(v) && typeof v.configured === 'boolean' && typeof v.enabled === 'boolean' && typeof v.bindPasswordSet === 'boolean';
export const readLdapSettings = (api: ServerApi) => run(() => api.identity.GET('/settings/ldap'), one<LdapSettings>(isLdapSettings));
export const saveLdapSettings = (api: ServerApi, body: LdapSettingsRequest) =>
  run(() => api.identity.PUT('/settings/ldap', { body }), one<LdapSettings>(isLdapSettings));
// Checks the given values without storing them, or the stored ones when none are given.
export const testLdapSettings = (api: ServerApi, settings: LdapSettingsRequest | null, username: string | null) =>
  run(() => api.identity.POST('/settings/ldap/test', { body: { ...(settings === null ? {} : { settings }), ...(username === null ? {} : { username }) } }),
    one<LdapTestResult>((v) => record(v) && typeof v.ok === 'boolean'));
// Portal accounts of customers (TASK-075): one organization each, optionally a contact, and the projects released to it.
const isPortalAccount = (v: unknown) => hasStrings(v, 'id', 'username', 'organizationId') && typeof (v as PortalAccount).active === 'boolean'
  && Array.isArray((v as PortalAccount).projectIds);
const isPortalOption = (v: unknown) => hasStrings(v, 'id', 'name') && Array.isArray((v as PortalOption).projects) && Array.isArray((v as PortalOption).contacts);
export const listPortalAccounts = (api: ServerApi) => run(() => api.portal.GET('/portal-accounts'), listOf<PortalAccount>(isPortalAccount));
export const listPortalOptions = (api: ServerApi) => run(() => api.portal.GET('/portal-accounts/options'), listOf<PortalOption>(isPortalOption));
export const createPortalAccount = (api: ServerApi, body: { username: string; displayName: string | null; organizationId: string; contactId: string | null; projectIds: string[] }) =>
  run(() => api.portal.POST('/portal-accounts', { body }),
    one<IssuedPortalAccount>((v) => record(v) && isPortalAccount(v.account) && typeof v.oneTimePassword === 'string'));
export const updatePortalAccount = (api: ServerApi, id: string, contactId: string | null, projectIds: string[]) =>
  run(() => api.portal.PUT('/portal-accounts/{accountId}', { params: { path: { accountId: id } }, body: { contactId, projectIds } }),
    one<PortalAccount>(isPortalAccount));
// What a portal account itself reads: its projects and the requests of its organization there.
export const listPortalProjects = (api: ServerApi) =>
  run(() => api.projects.GET('/portal/projects'), listOf<PortalProject>((v) => hasStrings(v, 'id', 'key', 'name')
    && Array.isArray((v as PortalProject).ticketTypes) && Array.isArray((v as PortalProject).statuses)));
// One page of the portal list, the newest first; a further page starts below the smallest number shown (TASK-078, F6).
export const PORTAL_PAGE = 50;
export const listPortalTickets = (api: ServerApi, projectId: string, filter?: PortalFilter, before?: number) =>
  run(() => api.tickets.GET('/portal/projects/{projectId}/tickets', { params: { path: { projectId }, query: {
    limit: PORTAL_PAGE, ...(before !== undefined ? { before } : {}),
    ...(filter?.status ? { status: filter.status } : {}), ...(filter?.state ? { state: filter.state } : {}), ...(filter?.q ? { q: filter.q } : {}),
    ...(filter?.tag ? { tag: filter.tag } : {}),
  } } }), listOf<Ticket>(isTicket));
// Tags in the portal (TASK-077): only tags visible to the organization, setting and removing them, creating one by name.
const isPortalTag = (v: unknown) => hasStrings(v, 'id', 'name') && typeof (v as PortalTag).own === 'boolean';
export const portalTicketTags = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.tags.GET('/portal/projects/{projectId}/tickets/{number}/tags', { params: { path: { projectId, number } } }),
    one<PortalTicketTags>((v) => record(v) && Array.isArray(v.items) && v.items.every(isPortalTag) && typeof v.writable === 'boolean'));
export const portalTagSuggestions = (api: ServerApi, projectId: string, q: string) =>
  run(() => api.tags.GET('/portal/projects/{projectId}/tags', { params: { path: { projectId }, query: strip(q) === '' ? {} : { q: strip(q) } } }),
    one<PortalTagSuggestions>((v) => record(v) && Array.isArray(v.items) && v.items.every(isPortalTag) && typeof v.create === 'boolean'));
export const assignPortalTag = (api: ServerApi, projectId: string, number: number, target: { readonly tagId: string } | { readonly name: string }) =>
  run(() => api.tags.POST('/portal/projects/{projectId}/tickets/{number}/tags', { params: { path: { projectId, number } }, body: target }),
    one<PortalTag>(isPortalTag));
export const removePortalTag = (api: ServerApi, projectId: string, number: number, tagId: string) =>
  run(() => api.tags.DELETE('/portal/projects/{projectId}/tickets/{number}/tags/{tagId}', { params: { path: { projectId, number, tagId } } }), nothing);
// The conversation of the portal (TASK-076): creating, the entries of a request, posts, the marker of new answers and files.
const isPortalFile = (v: unknown) => hasStrings(v, 'id', 'name', 'uploadedAt') && typeof (v as PortalFile).size === 'number';
const isPortalEntry = (v: unknown) => hasStrings(v, 'kind', 'id', 'at', 'author') && Array.isArray((v as PortalEntry).attachments);
const isPortalPost = (v: unknown) => hasStrings(v, 'id', 'authorKind', 'authorId', 'createdAt') && Array.isArray((v as PortalPost).attachments)
  && typeof (v as PortalPost).newAnswer === 'boolean' && typeof (v as PortalPost).version === 'number';
export const createPortalRequest = (api: ServerApi, projectId: string, body: { type: string; title: string; description: string | null }) =>
  run(() => api.helpdesk.POST('/portal/projects/{projectId}/tickets', { params: { path: { projectId } }, body }),
    one<{ readonly id: string; readonly number: number }>((v) => hasStrings(v, 'id') && typeof (v as { number: unknown }).number === 'number'));
export const listPortalActivity = (api: ServerApi, projectId: string) =>
  run(() => api.helpdesk.GET('/portal/projects/{projectId}/activity', { params: { path: { projectId } } }),
    listOf<PortalActivity>((v) => record(v) && typeof v.number === 'number' && typeof v.unread === 'boolean'));
export const readPortalConversation = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.helpdesk.GET('/portal/projects/{projectId}/tickets/{number}/conversation', { params: { path: { projectId, number } } }),
    listOf<PortalEntry>(isPortalEntry));
export const postInPortal = (api: ServerApi, projectId: string, number: number, body: string, attachmentIds: readonly string[]) =>
  run(() => api.helpdesk.POST('/portal/projects/{projectId}/tickets/{number}/conversation', { params: { path: { projectId, number } },
    body: { body, attachmentIds: [...attachmentIds] } }), one<PortalEntry>(isPortalEntry));
/** Acknowledges the conversation up to {@code position}, the highest position of an answer of the support shown (TASK-080, F2). */
export const markPortalSeen = (api: ServerApi, projectId: string, number: number, position: number) =>
  run(() => api.helpdesk.PUT('/portal/projects/{projectId}/tickets/{number}/seen', { params: { path: { projectId, number } }, body: { position } }), nothing);
export const listPortalAttachments = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.files.GET('/portal/projects/{projectId}/tickets/{number}/attachments', { params: { path: { projectId, number } } }),
    listOf<PortalFile>(isPortalFile));
export const uploadPortalAttachment = (api: ServerApi, projectId: string, number: number, file: File) =>
  run(() => api.files.POST('/portal/projects/{projectId}/tickets/{number}/attachments', {
    params: { path: { projectId, number }, query: { name: file.name } },
    body: file as unknown as string,
    bodySerializer: (body) => body as unknown as BodyInit,
    headers: { 'Content-Type': 'application/octet-stream' },
  }), one<PortalFile>(isPortalFile));
export const portalAttachmentUrl = (projectId: string, number: number, id: string) =>
  `/api/v1/portal/projects/${projectId}/tickets/${number}/attachments/${id}`;
export const listPortalPosts = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.helpdesk.GET('/projects/{projectId}/tickets/{number}/helpdesk/portal-posts', { params: { path: { projectId, number } } }),
    listOf<PortalPost>(isPortalPost));
export const answerInPortal = (api: ServerApi, projectId: string, number: number, body: string) =>
  run(() => api.helpdesk.POST('/projects/{projectId}/tickets/{number}/helpdesk/portal-posts', { params: { path: { projectId, number } }, body: { body } }),
    one<PortalPost>(isPortalPost));
export const readPortalTicket = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.tickets.GET('/portal/projects/{projectId}/tickets/{number}', { params: { path: { projectId, number } } }), one<Ticket>(isTicket));
export const readDirectory = (api: ServerApi) => run(() => api.identity.GET('/directory/accounts'), listOf<DirectoryEntry>(isDirectoryEntry));

// ---------------------------------------------------------------- projects

export const listProjects = (api: ServerApi) => run(() => api.projects.GET('/projects'), listOf<ProjectSummary>(isProjectSummary));
export const createProject = (api: ServerApi, key: string, name: string, description: string | null) =>
  run(() => api.projects.POST('/projects', { body: { key, name, description } }), one<Project>(isProject));
export const readProject = (api: ServerApi, id: string) =>
  run(() => api.projects.GET('/projects/{id}', { params: { path: { id } } }), one<Project>(isProject));
export const updateProject = (api: ServerApi, id: string, etag: string, name: string, description: string | null) =>
  run(() => api.projects.PUT('/projects/{id}', { params: { path: { id }, ...ifMatch(etag) }, body: { name, description } }), one<Project>(isProject));

// The configuration is edited as a draft and published as the next version (TASK-044). The draft has a revision of its own,
// sent back as If-Match; publishing needs the version of the project.
export const readDraft = (api: ServerApi, id: string) =>
  run(() => api.projects.GET('/projects/{id}/configuration/draft', { params: { path: { id } } }),
    one<ConfigurationDraft>((v) => record(v) && typeof v.revision === 'number' && typeof v.baseVersion === 'number' && record(v.configuration)));
export const saveDraft = (api: ServerApi, id: string, revisionEtag: string | null, baseVersion: number, configuration: Configuration) =>
  run(() => api.projects.PUT('/projects/{id}/configuration/draft', {
    params: { path: { id }, ...(revisionEtag === null ? {} : { header: { 'If-Match': revisionEtag } }) }, body: { baseVersion, configuration },
  }), one<ConfigurationDraft>((v) => record(v) && typeof v.revision === 'number' && record(v.configuration)));
export const discardDraft = (api: ServerApi, id: string, revisionEtag: string) =>
  run(() => api.projects.DELETE('/projects/{id}/configuration/draft', { params: { path: { id }, ...ifMatch(revisionEtag) } }), nothing);
export const publishDraft = (api: ServerApi, id: string, projectEtag: string, draftRevision: number,
  statusMapping: Readonly<Record<string, string>>, typeMapping: Readonly<Record<string, string>>) =>
  run(() => api.projects.POST('/projects/{id}/configuration/publish', {
    params: { path: { id }, ...ifMatch(projectEtag) }, body: { draftRevision, statusMapping: { ...statusMapping }, typeMapping: { ...typeMapping } },
  }), one<Project>(isProject));
export const readUsage = (api: ServerApi, id: string) =>
  run(() => api.projects.GET('/projects/{id}/configuration/usage', { params: { path: { id } } }),
    listOf<ConfigurationUsage>((v) => hasStrings(v, 'type', 'status') && typeof (v as ConfigurationUsage).count === 'number'));
export const listMembers = (api: ServerApi, id: string) =>
  run(() => api.projects.GET('/projects/{id}/members', { params: { path: { id } } }), listOf<Member>(isMember));
export const addMember = (api: ServerApi, id: string, etag: string, accountId: string) =>
  run(() => api.projects.PUT('/projects/{id}/members/{accountId}', { params: { path: { id, accountId }, ...ifMatch(etag) } }), listOf<Member>(isMember));
export const removeMember = (api: ServerApi, id: string, etag: string, accountId: string) =>
  run(() => api.projects.DELETE('/projects/{id}/members/{accountId}', { params: { path: { id, accountId }, ...ifMatch(etag) } }), listOf<Member>(isMember));

// ---------------------------------------------------------------- tickets

export type CustomValue = string | number | boolean;
export type CustomValues = Readonly<Record<string, CustomValue | null>>;

export interface TicketDraft {
  readonly type: string;
  readonly title: string;
  readonly description?: string | null;
  readonly assignee?: string | null;
  // Values of custom fields by key; null empties a field in a change.
  readonly customFields?: CustomValues;
}

export type TicketChange = Partial<{ title: string; description: string | null; type: string; status: string; assignee: string | null;
  customFields: CustomValues }>;

// The ticket list of a project with its filters and order (TASK-181); it filters and sorts all tickets of the project.
export type TicketListQuery = NonNullable<TicketOperations['listTickets']['parameters']['query']>;
export const listTickets = (api: ServerApi, projectId: string, query: TicketListQuery) =>
  run(() => api.tickets.GET('/projects/{projectId}/tickets', { params: { path: { projectId }, query },
    querySerializer: { array: { style: 'form', explode: true } } }), listOf<TicketListItem>(isTicket));
// The own open tickets and those whose deadline is at risk, across all projects (TASK-183).
const isWorkItem = (v: unknown) => hasStrings(v, 'projectId', 'key') && typeof (v as WorkItem).number === 'number';
export const readTicketWork = (api: ServerApi) => run(() => api.tickets.GET('/tickets/work'), one<TicketWork>((v) => record(v)
  && Array.isArray(v.assigned) && v.assigned.every(isWorkItem) && Array.isArray(v.atRisk) && v.atRisk.every(isWorkItem)));
export const createTicket = (api: ServerApi, projectId: string, draft: TicketDraft) =>
  run(() => api.tickets.POST('/projects/{projectId}/tickets', { params: { path: { projectId } }, body: draft }), one<Ticket>(isTicket));
export const readTicket = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.tickets.GET('/projects/{projectId}/tickets/{number}', { params: { path: { projectId, number } } }), one<Ticket>(isTicket));
export const updateTicket = (api: ServerApi, projectId: string, number: number, etag: string, change: TicketChange) =>
  run(() => api.tickets.PATCH('/projects/{projectId}/tickets/{number}', { params: { path: { projectId, number }, ...ifMatch(etag) }, body: change }),
    one<Ticket>(isTicket));
export const readHistory = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.tickets.GET('/projects/{projectId}/tickets/{number}/history', { params: { path: { projectId, number } } }),
    listOf<HistoryEntry>(isHistoryEntry));

// ---------------------------------------------------------------- tags

export const companyTags = (api: ServerApi) => run(() => api.tags.GET('/tags'), listOf<Tag>(isTag));
export const projectTags = (api: ServerApi, projectId: string) =>
  run(() => api.tags.GET('/projects/{projectId}/catalog/tags', { params: { path: { projectId } } }), listOf<Tag>(isTag));
export const createProjectTag = (api: ServerApi, projectId: string, name: string) =>
  run(() => api.tags.POST('/projects/{projectId}/catalog/tags', { params: { path: { projectId } }, body: { name } }), one<Tag>(isTag));
export const createCompanyTag = (api: ServerApi, name: string) => run(() => api.tags.POST('/tags', { body: { name } }), one<Tag>(isTag));
export const ticketTags = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.tags.GET('/projects/{projectId}/tickets/{number}/tags', { params: { path: { projectId, number } } }), listOf<Tag>(isTag));
export const assignTicketTag = (api: ServerApi, projectId: string, number: number, tagId: string) =>
  run(() => api.tags.POST('/projects/{projectId}/tickets/{number}/tags', { params: { path: { projectId, number } }, // The default catalog is not sent; the server reads it only together with a name.
    body: { tagId } as { tagId: string; catalog: 'project' } }), nothing);
// A name the catalog does not hold yet is created there in the same request (TASK-028).
export const assignTicketTagByName = (api: ServerApi, projectId: string, number: number, name: string, catalog: 'company' | 'project') =>
  run(() => api.tags.POST('/projects/{projectId}/tickets/{number}/tags', { params: { path: { projectId, number } }, body: { name, catalog } }), nothing);
export const removeTicketTag = (api: ServerApi, projectId: string, number: number, tagId: string) =>
  run(() => api.tags.DELETE('/projects/{projectId}/tickets/{number}/tags/{tagId}', { params: { path: { projectId, number, tagId } } }), nothing);

// The catalog a page maintains: the company catalog, or the catalog of one project (TASK-072).
export type TagScope = { readonly kind: 'company' } | { readonly kind: 'project'; readonly projectId: string };

export interface CatalogQuery {
  readonly q: string;
  readonly archived: boolean;
  // The last tag of the previous page: its name and identifier, since one catalog holds a name once per audience (TASK-079, F4).
  readonly after: { readonly name: string; readonly id: string } | null;
}

export const CATALOG_PAGE = 50;

export const catalogTags = (api: ServerApi, scope: TagScope, query: CatalogQuery) => {
  const params = { ...(strip(query.q) === '' ? {} : { q: strip(query.q) }), archived: query.archived, usage: true, limit: CATALOG_PAGE,
    ...(query.after === null ? {} : { after: query.after.name, afterId: query.after.id }) };
  return scope.kind === 'company'
    ? run(() => api.tags.GET('/tags', { params: { query: params } }), listOf<Tag>(isTag))
    : run(() => api.tags.GET('/projects/{projectId}/catalog/tags', { params: { path: { projectId: scope.projectId }, query: params } }), listOf<Tag>(isTag));
};

export interface TagChange {
  readonly name?: string;
  readonly description?: string | null;
  readonly color?: TagColor | null;
  readonly archived?: boolean;
  readonly visibility?: TagVisibility;
  readonly forAllCustomers?: true;
}

export const changeTag = (api: ServerApi, scope: TagScope, id: string, etag: string, change: TagChange) => scope.kind === 'company'
  ? run(() => api.tags.PATCH('/tags/{tagId}', { params: { path: { tagId: id }, ...ifMatch(etag) }, body: change }), one<Tag>(isTag))
  : run(() => api.tags.PATCH('/projects/{projectId}/catalog/tags/{tagId}', { params: { path: { projectId: scope.projectId, tagId: id }, ...ifMatch(etag) },
    body: change }), one<Tag>(isTag));

export const previewMerge = (api: ServerApi, scope: TagScope, id: string, into: string) => scope.kind === 'company'
  ? run(() => api.tags.GET('/tags/{tagId}/merge', { params: { path: { tagId: id }, query: { into } } }), one<TagMergePreview>(isMergePreview))
  : run(() => api.tags.GET('/projects/{projectId}/catalog/tags/{tagId}/merge', { params: { path: { projectId: scope.projectId, tagId: id }, query: { into } } }),
    one<TagMergePreview>(isMergePreview));

// The version of the source goes along as If-Match; the answer is the target.
export const mergeTag = (api: ServerApi, scope: TagScope, id: string, version: number, into: string) => scope.kind === 'company'
  ? run(() => api.tags.POST('/tags/{tagId}/merge', { params: { path: { tagId: id }, ...ifMatch(`"${version}"`) }, body: { into } }), one<Tag>(isTag))
  : run(() => api.tags.POST('/projects/{projectId}/catalog/tags/{tagId}/merge', { params: { path: { projectId: scope.projectId, tagId: id },
    ...ifMatch(`"${version}"`) }, body: { into } }), one<Tag>(isTag));

// Suggestions while typing: from the company catalog for projects, with the catalog of the project for its tickets.
// Filters and removals also offer archived tags, new assignments never (TASK-086, Codex F3).
export const tagSuggestions = (api: ServerApi, projectId: string | null, q: string, archived = false) => {
  const query = { ...(strip(q) === '' ? {} : { q: strip(q) }), ...(archived ? { archived: true } : {}) };
  return projectId === null
    ? run(() => api.tags.GET('/tags/suggestions', { params: { query } }), one<TagSuggestions>(isSuggestions))
    : run(() => api.tags.GET('/projects/{projectId}/catalog/suggestions', { params: { path: { projectId }, query } }), one<TagSuggestions>(isSuggestions));
};

// Tags by identifier, archived and merged ones included, so a history names tags that left the catalog.
export const lookupTags = (api: ServerApi, projectId: string, ids: readonly string[]) =>
  run(() => api.tags.GET('/projects/{projectId}/catalog/lookup', { params: { path: { projectId }, query: { id: [...ids] } } }), listOf<Tag>(isTag));

// The lookup takes up to 100 identifiers; longer lists are asked in parts and joined (TASK-086, Codex H3).
export const TAG_LOOKUP_MAX = 100;
export async function lookupAllTags(api: ServerApi, projectId: string, ids: readonly string[]): Promise<Result<Tag[]>> {
  const parts: (readonly string[])[] = [];
  for (let start = 0; start < ids.length; start += TAG_LOOKUP_MAX) parts.push(ids.slice(start, start + TAG_LOOKUP_MAX));
  const answers = await Promise.all(parts.map((part) => lookupTags(api, projectId, part)));
  const tags: Tag[] = [];
  for (const answer of answers) {
    if (answer.kind !== 'ok') return answer;
    tags.push(...answer.data.value);
  }
  return { kind: 'ok', data: { value: tags, etag: null } };
}

// Bulk change (TASK-073): each ticket is checked and changed for itself; the answer counts and names what was readable.
export type TagBulkResult = TagTypes['schemas']['BulkResult'];
export const TAG_BULK_TICKETS = 500;
export const bulkTicketTags = (api: ServerApi, action: 'add' | 'remove', tags: readonly string[], tickets: readonly string[]) =>
  run(() => api.tags.POST('/tags/bulk', { body: { action, tags: [...tags], tickets: [...tickets] } }),
    one<TagBulkResult>((v) => record(v) && typeof v.changed === 'number' && Array.isArray(v.items)));

export const assignedProjectTags = (api: ServerApi, projectId: string) =>
  run(() => api.tags.GET('/projects/{projectId}/tags', { params: { path: { projectId } } }), listOf<Tag>(isTag));
export const assignProjectTag = (api: ServerApi, projectId: string, target: { readonly tagId: string } | { readonly name: string }) =>
  run(() => api.tags.POST('/projects/{projectId}/tags', { params: { path: { projectId } }, body: target as { tagId: string } }), nothing);
export const removeProjectTag = (api: ServerApi, projectId: string, tagId: string) =>
  run(() => api.tags.DELETE('/projects/{projectId}/tags/{tagId}', { params: { path: { projectId, tagId } } }), nothing);

// ---------------------------------------------------------------- attachments (TASK-051)

/** The attachments of a ticket and the largest file the server accepts, or null when it does not say (review F8 of TASK-051). */
export interface AttachmentList {
  readonly items: readonly Attachment[];
  readonly maxBytes: number | null;
}

export const listAttachments = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.files.GET('/projects/{projectId}/tickets/{number}/attachments', { params: { path: { projectId, number } } }),
    (value, headers): AttachmentList | null => {
      const items = listOf<Attachment>(isAttachment)(value);
      const limit = Number(headers.get('X-Attachment-Max-Bytes'));
      return items === null ? null : { items, maxBytes: Number.isSafeInteger(limit) && limit > 0 ? limit : null };
    });
// The file is the raw body of the request; the server cleans the name, so it is sent as it is (encoded by the client library).
export const uploadAttachment = (api: ServerApi, projectId: string, number: number, file: File) =>
  run(() => api.files.POST('/projects/{projectId}/tickets/{number}/attachments', {
    params: { path: { projectId, number }, query: { name: file.name } },
    body: file as unknown as string,
    bodySerializer: (body) => body as unknown as BodyInit,
    headers: { 'Content-Type': 'application/octet-stream' },
  }), one<Attachment>(isAttachment));
export const setAttachmentVisibility = (api: ServerApi, projectId: string, number: number, id: string, visibility: AttachmentVisibility) =>
  run(() => api.files.PATCH('/projects/{projectId}/tickets/{number}/attachments/{id}', { params: { path: { projectId, number, id } }, body: { visibility } }),
    one<Attachment>(isAttachment));
export const removeAttachment = (api: ServerApi, projectId: string, number: number, id: string) =>
  run(() => api.files.DELETE('/projects/{projectId}/tickets/{number}/attachments/{id}', { params: { path: { projectId, number, id } } }), nothing);
// A link, not a request: the browser saves the file itself, with the session cookie and the headers of the download.
export const attachmentUrl = (projectId: string, number: number, id: string) => `/api/v1/projects/${projectId}/tickets/${number}/attachments/${id}`;

/**
 * Asks with HEAD whether a download can succeed, so a missing file, a withdrawn right or an unreachable store is explained
 * instead of ending in a cancelled download without a word (review F4 of TASK-051). The download itself stays a link.
 */
export const checkAttachment = (api: ServerApi, projectId: string, number: number, id: string) =>
  guarded(async (): Promise<Result<true>> => {
    const response = await api.head(`/projects/${projectId}/tickets/${number}/attachments/${id}`);
    return response.ok ? { kind: 'ok', data: { value: true, etag: null } }
      : { kind: 'problem', problem: readProblem(response.status, null, response.headers.get('X-Correlation-Id')) };
  });

// ---------------------------------------------------------------- search

// How the chosen tags filter (TASK-073): all of them, at least one, none of them, or tickets without any tag.
export type TagMatch = 'all' | 'any' | 'none' | 'untagged';
export const TAG_FILTER_MAX = 10;

export interface TicketQuery {
  readonly q?: string;
  readonly project?: readonly string[];
  readonly status?: readonly string[];
  readonly tag?: readonly string[];
  readonly tagMatch?: TagMatch;
  readonly limit?: number;
  readonly offset?: number;
}

export const searchTickets = (api: ServerApi, query: TicketQuery) =>
  run(() => api.search.GET('/search/tickets', {
    params: { query: { ...(query.q ? { q: query.q } : {}), ...(query.project?.length ? { project: [...query.project] } : {}),
      ...(query.status?.length ? { status: [...query.status] } : {}),
      ...(query.tagMatch !== 'untagged' && query.tag?.length ? { tag: [...query.tag] } : {}),
      // Any or none without a tag asks nothing, as all without a tag does.
      ...(query.tagMatch === 'untagged' || ((query.tagMatch === 'any' || query.tagMatch === 'none') && query.tag?.length) ? { tagMatch: query.tagMatch } : {}),
      limit: query.limit ?? 20, offset: query.offset ?? 0 } },
    querySerializer: { array: { style: 'form', explode: true } },
  }), one<{ total: number; items: TicketHit[] }>(isPage((v) => hasStrings(v, 'id', 'key', 'projectId'))));
// Projects (TASK-029): company tags only; with paging for the projects area of the search (TASK-104).
export interface ProjectSearchQuery {
  readonly q: string;
  readonly tag?: readonly string[];
  readonly tagMatch?: TagMatch;
  readonly offset?: number;
}
export const searchProjects = (api: ServerApi, query: string | ProjectSearchQuery) => {
  const { q, tag, tagMatch, offset } = typeof query === 'string' ? { q: query } as ProjectSearchQuery : query;
  return run(() => api.search.GET('/search/projects', {
    params: { query: { ...(q ? { q } : {}), ...(tagMatch !== 'untagged' && tag?.length ? { tag: [...tag] } : {}),
      ...(tagMatch === 'untagged' || ((tagMatch === 'any' || tagMatch === 'none') && tag?.length) ? { tagMatch } : {}),
      limit: 20, offset: offset ?? 0 } },
    querySerializer: { array: { style: 'form', explode: true } },
  }), one<{ total: number; items: ProjectHit[] }>(isPage((v) => hasStrings(v, 'id', 'key', 'name'))));
};

// The overview "Alle" and the quick search (TASK-104): five hits and the total per area, null for an area without a right,
// and the object the text names exactly when the person may read it.
export type SearchDirect = SearchTypes['schemas']['Direct'];
export interface SearchOverview {
  readonly tickets: { total: number; items: TicketHit[] } | null;
  readonly projects: { total: number; items: ProjectHit[] } | null;
  readonly wiki: { total: number; items: WikiHit[] } | null;
  readonly requirements: { total: number; items: RequirementHit[] } | null;
  readonly direct: SearchDirect | null;
}
const isArea = (v: unknown) => v === null || isPage(record)(v);
export const searchAll = (api: ServerApi, q: string, preferred: string) =>
  run(() => api.search.GET('/search/all', { params: { query: { ...(q ? { q } : {}), preferred: preferred === 'en' ? 'en' : 'de' } } }),
    one<SearchOverview>((v) => record(v) && isArea(v.tickets) && isArea(v.projects) && isArea(v.wiki) && isArea(v.requirements)
      && (v.direct === null || hasStrings(v.direct, 'kind', 'id', 'projectId', 'key'))));

// Wiki pages (TASK-102): published revisions, or the drafts on request; archived pages on request; both languages unless one
// is chosen. `preferred` is the language of the interface, in which a page is shown when both of its versions match.
export interface WikiSearchQuery {
  readonly q: string;
  readonly project?: string;
  readonly language?: 'de' | 'en';
  readonly preferred: string;
  readonly drafts: boolean;
  readonly archived: boolean;
  readonly offset?: number;
}
export const searchWiki = (api: ServerApi, query: WikiSearchQuery) =>
  run(() => api.search.GET('/search/wiki', {
    params: { query: { ...(query.q ? { q: query.q } : {}), ...(query.project ? { project: [query.project] } : {}),
      ...(query.language ? { language: query.language } : {}), preferred: query.preferred === 'en' ? 'en' : 'de',
      ...(query.drafts ? { drafts: 'true' as const } : {}), ...(query.archived ? { archived: 'true' as const } : {}),
      limit: 20, offset: query.offset ?? 0 } },
    querySerializer: { array: { style: 'form', explode: true } },
  }), one<{ total: number; items: WikiHit[] }>(isPage((v) => hasStrings(v, 'id', 'projectId', 'title', 'stage', 'language'))));

// The requirements of the search (TASK-103): the current revision, or with `approved` the newest approved one, never both.
export interface RequirementSearchQuery {
  readonly q: string;
  readonly project?: string;
  readonly approved: boolean;
  readonly status?: 'draft' | 'review' | 'approved' | 'discarded';
  readonly priority?: 'low' | 'normal' | 'high' | 'critical';
  readonly owner?: string;
  readonly everApproved?: boolean;
  readonly offset?: number;
}
export const searchRequirements = (api: ServerApi, query: RequirementSearchQuery) =>
  run(() => api.search.GET('/search/requirements', {
    params: { query: { ...(query.q ? { q: query.q } : {}), ...(query.project ? { project: [query.project] } : {}),
      ...(query.approved ? { stage: 'approved' as const } : {}), ...(query.status ? { status: [query.status] } : {}),
      ...(query.priority ? { priority: [query.priority] } : {}), ...(query.owner ? { owner: [query.owner] } : {}),
      ...(query.everApproved === undefined ? {} : { approved: query.everApproved ? 'true' as const : 'false' as const }),
      limit: 20, offset: query.offset ?? 0 } },
    querySerializer: { array: { style: 'form', explode: true } },
  }), one<{ total: number; items: RequirementHit[] }>(isPage((v) => hasStrings(v, 'id', 'projectId', 'key', 'status', 'stage'))));

// ---------------------------------------------------------------- groups and rights

export const permissionCatalog = (api: ServerApi) =>
  run(() => api.permissions.GET('/permissions/catalog'), one<Catalog>((v) => record(v) && Array.isArray(v.companyActions) && Array.isArray(v.projectActions) && Array.isArray(v.fields)));
export const listGroups = (api: ServerApi) => run(() => api.permissions.GET('/permissions/groups'), listOf<Group>(isGroup));
export const createGroup = (api: ServerApi, name: string) =>
  run(() => api.permissions.POST('/permissions/groups', { body: { name } }), one<GroupDetail>(isGroupDetail));
export const readGroup = (api: ServerApi, groupId: string) =>
  run(() => api.permissions.GET('/permissions/groups/{groupId}', { params: { path: { groupId } } }), one<GroupDetail>(isGroupDetail));

// A change answers with the group, or with nothing when the person took the right to manage groups from themselves.
const detailOrNothing = (value: unknown): GroupDetail | 'gone' | null => (value === undefined ? 'gone' : isGroupDetail(value) ? (value as GroupDetail) : null);

export const setGroupMember = (api: ServerApi, groupId: string, accountId: string, enabled: boolean) =>
  run(() => (enabled
    ? api.permissions.PUT('/permissions/groups/{groupId}/members/{accountId}', { params: { path: { groupId, accountId } } })
    : api.permissions.DELETE('/permissions/groups/{groupId}/members/{accountId}', { params: { path: { groupId, accountId } } })), detailOrNothing);
export const setGroupAction = (api: ServerApi, groupId: string, action: string, projectId: string | null, enabled: boolean) =>
  run(() => api.permissions.PUT('/permissions/groups/{groupId}/actions', { params: { path: { groupId } }, body: { action, projectId, enabled } }), detailOrNothing);
// A fixed field of a ticket, or a custom field of a project as custom.<key>.
export type TicketField = string;

export const AUDIT_PAGE = 50;
const isAuditEntry = (v: unknown) => hasStrings(v, 'id', 'actorId', 'occurredAt', 'operation') && typeof (v as AuditEntry).rightsVersion === 'number';
// Newest first; the next page starts below the lowest rights version of the previous one (TASK-043).
export const readAudit = (api: ServerApi, before: number | null) =>
  run(() => api.permissions.GET('/permissions/audit', { params: { query: { limit: AUDIT_PAGE, ...(before === null ? {} : { before }) } } }),
    listOf<AuditEntry>(isAuditEntry));
export const readProjectRights = (api: ServerApi, projectId: string) =>
  run(() => api.permissions.GET('/permissions/projects/{projectId}/groups', { params: { path: { projectId } } }),
    one<ProjectRights>((v) => record(v) && Array.isArray(v.actions) && Array.isArray(v.fields) && Array.isArray(v.groups)
      && v.groups.every((group) => isGroup(group) && Array.isArray((group as ProjectGroup).actions) && Array.isArray((group as ProjectGroup).fields))));

// Field rules belong to a kind of object: tickets, or requirements since TASK-096.
export type FieldResource = 'ticket' | 'requirement';
export const setGroupField = (api: ServerApi, groupId: string, field: TicketField, projectId: string | null,
  operation: 'read' | 'write', effect: 'allow' | 'deny' | 'remove', resourceType: FieldResource = 'ticket') =>
  run(() => api.permissions.PUT('/permissions/groups/{groupId}/fields', { params: { path: { groupId } }, body: { resourceType, field, projectId, operation, effect } }), detailOrNothing);

// ---------------------------------------------------------------- background jobs (TASK-054)

export const JOB_STATES: readonly JobState[] = ['queued', 'running', 'succeeded', 'failed', 'cancelled'];
export const JOBS_PAGE = 50;
const isJob = (v: unknown) => hasStrings(v, 'id', 'kind', 'state', 'runAt', 'createdAt') && typeof (v as Job).position === 'number'
  && typeof (v as Job).attempts === 'number' && typeof (v as Job).maxAttempts === 'number';
const isJobSummary = (v: unknown) => record(v) && record(v.states) && JOB_STATES.every((state) => typeof (v.states as Record<string, unknown>)[state] === 'number')
  && typeof v.activeWorkers === 'number' && typeof v.backlog === 'boolean';
export const readJobSummary = (api: ServerApi) => run(() => api.jobs.GET('/jobs/summary'), one<JobSummary>(isJobSummary));
// Newest first; the next page starts below the smallest position of the previous one.
export const listJobs = (api: ServerApi, state: JobState | null, before: number | null) =>
  run(() => api.jobs.GET('/jobs', { params: { query: { limit: JOBS_PAGE, ...(state === null ? {} : { state }), ...(before === null ? {} : { before }) } } }),
    listOf<Job>(isJob));
export const retryJob = (api: ServerApi, id: string) => run(() => api.jobs.POST('/jobs/{id}/retry', { params: { path: { id } } }), one<Job>(isJob));
export const cancelJob = (api: ServerApi, id: string) => run(() => api.jobs.POST('/jobs/{id}/cancel', { params: { path: { id } } }), one<Job>(isJob));

// ---------------------------------------------------------------- mail notifications (TASK-194)

export const NOTIFICATIONS_PAGE = 50;
export const NOTIFICATION_STATES: readonly NotificationItem['state'][] = ['pending', 'sending', 'sent', 'skipped', 'failed', 'uncertain'];
const isNotificationSettings = (v: unknown) => record(v) && typeof v.version === 'number' && typeof v.senderUsable === 'boolean' && Array.isArray(v.senders)
  && (v.language === 'de' || v.language === 'en') && typeof v.assignment === 'boolean' && typeof v.answer === 'boolean' && typeof v.escalation === 'boolean';
const isNotificationItem = (v: unknown) => hasStrings(v, 'id', 'kind', 'state', 'createdAt') && typeof (v as NotificationItem).position === 'number'
  && NOTIFICATION_STATES.includes((v as NotificationItem).state)
  && ((v as NotificationItem).clearedAt === null || typeof (v as NotificationItem).clearedAt === 'string');
export const readNotificationSettings = (api: ServerApi) =>
  run(() => api.notifications.GET('/notifications/settings'), one<NotificationSettings>(isNotificationSettings));
export const saveNotificationSettings = (api: ServerApi, etag: string, body: NotificationSettingsRequest) =>
  run(() => api.notifications.PUT('/notifications/settings', { params: ifMatch(etag), body }), one<NotificationSettings>(isNotificationSettings));
// Newest first; the next page starts below the smallest position of the previous one.
export const listNotifications = (api: ServerApi, before: number | null) =>
  run(() => api.notifications.GET('/notifications/items', { params: { query: { limit: NOTIFICATIONS_PAGE, ...(before === null ? {} : { before }) } } }),
    listOf<NotificationItem>(isNotificationItem));
// Marks an uncertain notification as looked at; nothing is sent again (TASK-196).
export const clearNotification = (api: ServerApi, id: string) =>
  run(() => api.notifications.POST('/notifications/items/{id}/clear', { params: { path: { id } } }), one<NotificationItem>(isNotificationItem));
export const changeAccountEmail = (api: ServerApi, id: string, email: string | null) =>
  run(() => api.identity.PUT('/accounts/{accountId}/email', { params: { path: { accountId: id } }, body: { email } }), one<Account>(isAccount));

// ---------------------------------------------------------------- operations state (TASK-133)

export const OPERATIONS_LEVELS: readonly OperationsLevel[] = ['ok', 'warning', 'critical'];
const isLevel = (v: unknown) => typeof v === 'string' && (OPERATIONS_LEVELS as readonly string[]).includes(v);
const isOperationsReport = (v: unknown) => record(v) && isLevel(v.status) && typeof v.checkedAt === 'string' && typeof v.version === 'string'
  && record(v.database) && isLevel(v.database.status) && record(v.fileStore) && isLevel(v.fileStore.status) && typeof v.fileStore.percentUsed === 'number'
  && (v.jobs === undefined || (record(v.jobs) && isLevel(v.jobs.status)))
  && (v.mailReplies === undefined || (record(v.mailReplies) && isLevel(v.mailReplies.status)))
  && (v.mailboxes === undefined || (record(v.mailboxes) && isLevel(v.mailboxes.status) && (v.mailboxes.items === undefined || Array.isArray(v.mailboxes.items))))
  && (v.backup === undefined || (record(v.backup) && isLevel(v.backup.status) && typeof v.backup.reported === 'boolean'));
export const readOperations = (api: ServerApi) => run(() => api.operations.GET('/operations/overview'), one<OperationsReport>(isOperationsReport));

// ---------------------------------------------------------------- helpdesk (TASK-057)

export const HELPDESK_STATES: readonly MessageState[] = ['review', 'automatic', 'ticket', 'discarded'];
export const INBOX_PAGE = 50;
const isCustomer = (v: unknown) => hasStrings(v, 'id', 'name') && Array.isArray((v as Customer).projects) && typeof (v as Customer).version === 'number';
const isContact = (v: unknown) => hasStrings(v, 'id', 'customerId', 'name') && Array.isArray((v as Contact).addresses);
const isMailbox = (v: unknown) => hasStrings(v, 'id', 'name', 'projectId', 'imapHost', 'username') && typeof (v as Mailbox).passwordSet === 'boolean'
  && record((v as Mailbox).status);
const isMessage = (v: unknown) => hasStrings(v, 'id', 'projectId', 'receivedAt', 'state') && typeof (v as MailMessage).version === 'number'
  && Array.isArray((v as MailMessage).attachments);
const isTicketHelpdesk = (v: unknown) => record(v) && Array.isArray(v.readable) && Array.isArray(v.writable);

export const readHelpdeskStatus = (api: ServerApi) =>
  run(() => api.helpdesk.GET('/helpdesk/status'), one<HelpdeskStatus>((v) => record(v) && typeof v.secretKey === 'boolean'));
export const listCustomers = (api: ServerApi) => run(() => api.helpdesk.GET('/helpdesk/customers'), listOf<Customer>(isCustomer));
export const createCustomer = (api: ServerApi, name: string, projects: readonly string[]) =>
  run(() => api.helpdesk.POST('/helpdesk/customers', { body: { name, projects: [...projects] } }), one<Customer>(isCustomer));
export const updateCustomer = (api: ServerApi, id: string, version: number, name: string, projects: readonly string[]) =>
  run(() => api.helpdesk.PUT('/helpdesk/customers/{id}', { params: { path: { id }, ...ifMatch(`"${version}"`) }, body: { name, projects: [...projects] } }),
    one<Customer>(isCustomer));
export const listContacts = (api: ServerApi) => run(() => api.helpdesk.GET('/helpdesk/contacts'), listOf<Contact>(isContact));
export const createContact = (api: ServerApi, customerId: string, name: string, addresses: readonly string[], language: ContactLanguage = 'de') =>
  run(() => api.helpdesk.POST('/helpdesk/contacts', { body: { customerId, name, addresses: [...addresses], language } }), one<Contact>(isContact));
export const updateContact = (api: ServerApi, id: string, version: number, customerId: string, name: string, addresses: readonly string[],
  language?: ContactLanguage) =>
  run(() => api.helpdesk.PUT('/helpdesk/contacts/{id}', { params: { path: { id }, ...ifMatch(`"${version}"`) },
    body: { customerId, name, addresses: [...addresses], ...(language === undefined ? {} : { language }) } }),
    one<Contact>(isContact));
export const listMailboxes = (api: ServerApi) => run(() => api.helpdesk.GET('/helpdesk/mailboxes'), listOf<Mailbox>(isMailbox));
export const createMailbox = (api: ServerApi, body: MailboxRequest) =>
  run(() => api.helpdesk.POST('/helpdesk/mailboxes', { body }), one<Mailbox>(isMailbox));
export const updateMailbox = (api: ServerApi, id: string, version: number, body: MailboxRequest) =>
  run(() => api.helpdesk.PUT('/helpdesk/mailboxes/{id}', { params: { path: { id }, ...ifMatch(`"${version}"`) }, body }), one<Mailbox>(isMailbox));
export const testMailbox = (api: ServerApi, id: string) =>
  run(() => api.helpdesk.POST('/helpdesk/mailboxes/{id}/test', { params: { path: { id } } }), one<MailboxTest>((v) => record(v) && typeof v.ok === 'boolean'));

// Newest first; the next page starts below the receipt time of the last mail.
export const listInbox = (api: ServerApi, state: MessageState, before: string | null) =>
  run(() => api.helpdesk.GET('/helpdesk/inbox', { params: { query: { state, limit: INBOX_PAGE, ...(before === null ? {} : { before }) } } }),
    listOf<MailMessage>(isMessage));
export const readInboxSummary = (api: ServerApi) =>
  run(() => api.helpdesk.GET('/helpdesk/inbox/summary'), one<InboxSummary>((v) => record(v) && typeof v.review === 'number' && typeof v.automatic === 'number'));
export const readInboxMessage = (api: ServerApi, id: string) =>
  run(() => api.helpdesk.GET('/helpdesk/inbox/{id}', { params: { path: { id } } }), one<MailMessage>(isMessage));
export const listCandidates = (api: ServerApi, id: string) =>
  run(() => api.helpdesk.GET('/helpdesk/inbox/{id}/candidates', { params: { path: { id } } }),
    listOf<Candidate>((v) => hasStrings(v, 'contactId', 'contactName', 'customerId', 'customerName')));
export const ticketFromMessage = (api: ServerApi, id: string, etag: string, contactId: string | null) =>
  run(() => api.helpdesk.POST('/helpdesk/inbox/{id}/ticket', { params: { path: { id }, ...ifMatch(etag) }, body: { contactId } }),
    one<CreatedFromMail>((v) => hasStrings(v, 'ticketId', 'projectId') && typeof (v as CreatedFromMail).number === 'number'));
export const discardMessage = (api: ServerApi, id: string, etag: string, reason: string) =>
  run(() => api.helpdesk.POST('/helpdesk/inbox/{id}/discard', { params: { path: { id }, ...ifMatch(etag) }, body: { reason } }), one<MailMessage>(isMessage));

export const readTicketHelpdesk = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.helpdesk.GET('/projects/{projectId}/tickets/{number}/helpdesk', { params: { path: { projectId, number } } }),
    one<TicketHelpdesk>(isTicketHelpdesk));
export const ticketCustomerOptions = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.helpdesk.GET('/projects/{projectId}/tickets/{number}/helpdesk/options', { params: { path: { projectId, number } } }),
    listOf<CustomerOption>((v) => hasStrings(v, 'id', 'name') && Array.isArray((v as CustomerOption).contacts)));
export const setTicketCustomer = (api: ServerApi, projectId: string, number: number, customerId: string | null, contactId: string | null) =>
  run(() => api.helpdesk.PUT('/projects/{projectId}/tickets/{number}/helpdesk/customer', { params: { path: { projectId, number } }, body: { customerId, contactId } }),
    one<TicketHelpdesk>(isTicketHelpdesk));

// ---------------------------------------------------------------- replies (TASK-058)

const isReply = (v: unknown) => hasStrings(v, 'id', 'toAddress', 'subject', 'state') && typeof (v as Reply).version === 'number';
export const readReplyForm = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.helpdesk.GET('/projects/{projectId}/tickets/{number}/helpdesk/reply', { params: { path: { projectId, number } } }),
    one<ReplyForm>((v) => record(v) && Array.isArray(v.mailboxes) && Array.isArray(v.recipients)));
// The finished mail of a reply before it is confirmed (TASK-082): in the template and the language of the contact.
const isMail = (v: unknown) => hasStrings(v, 'language', 'text', 'html') && record((v as ReplyMail).parts);
export const previewReply = (api: ServerApi, projectId: string, number: number, mailboxId: string, to: string, subject: string, body: string) =>
  run(() => api.helpdesk.POST('/projects/{projectId}/tickets/{number}/helpdesk/reply/preview', { params: { path: { projectId, number } },
    body: { mailboxId, to, subject, body } }), one<ReplyMail>(isMail));
export const sendReply = (api: ServerApi, projectId: string, number: number, mailboxId: string, to: string, subject: string, body: string) =>
  run(() => api.helpdesk.POST('/projects/{projectId}/tickets/{number}/helpdesk/replies', { params: { path: { projectId, number } },
    body: { mailboxId, to, subject, body } }), one<Reply>(isReply));
export const sendReplyAgain = (api: ServerApi, projectId: string, number: number, replyId: string, version: number, duplicateAccepted: boolean) =>
  run(() => api.helpdesk.POST('/projects/{projectId}/tickets/{number}/helpdesk/replies/{replyId}/send', {
    params: { path: { projectId, number, replyId }, ...ifMatch(`"${version}"`) }, body: { duplicateAccepted } }), one<Reply>(isReply));
export const settleReply = (api: ServerApi, projectId: string, number: number, replyId: string, version: number) =>
  run(() => api.helpdesk.POST('/projects/{projectId}/tickets/{number}/helpdesk/replies/{replyId}/settle', {
    params: { path: { projectId, number, replyId }, ...ifMatch(`"${version}"`) } }), one<Reply>(isReply));
export const listOpenReplies = (api: ServerApi) =>
  run(() => api.helpdesk.GET('/helpdesk/replies'), listOf<OpenReply>((v) => hasStrings(v, 'id', 'projectId', 'state') && typeof (v as OpenReply).number === 'number'));
export const attachMessage = (api: ServerApi, id: string, etag: string) =>
  run(() => api.helpdesk.POST('/helpdesk/inbox/{id}/attach', { params: { path: { id }, ...ifMatch(etag) } }),
    one<CreatedFromMail>((v) => hasStrings(v, 'ticketId', 'projectId') && typeof (v as CreatedFromMail).number === 'number'));

// ---------------------------------------------------------------- new answers (TASK-067)

export const readNewAnswers = (api: ServerApi) =>
  run(() => api.helpdesk.GET('/helpdesk/answers'), listOf<NewAnswer>((v) => hasStrings(v, 'id', 'projectId', 'receivedAt')
    && ((v as NewAnswer).kind === 'mail' || (v as NewAnswer).kind === 'post')
    && typeof (v as NewAnswer).number === 'number' && typeof (v as NewAnswer).version === 'number'));
export const markAnswerSeen = (api: ServerApi, id: string, version: number) =>
  run(() => api.helpdesk.POST('/helpdesk/answers/{id}/seen', { params: { path: { id }, ...ifMatch(`"${version}"`) } }),
    one<SeenAnswer>((v) => hasStrings(v, 'id') && typeof (v as SeenAnswer).version === 'number'));

// ---------------------------------------------------------------- service deadlines (TASK-068)

export const SLA_PRIORITIES: readonly SlaPriority[] = ['low', 'normal', 'high', 'critical'];
const isSlaCalendar = (v: unknown) => hasStrings(v, 'id', 'name', 'timeZone') && typeof (v as SlaCalendar).version === 'number'
  && Array.isArray((v as SlaCalendar).week);
const isSlaRule = (v: unknown) => hasStrings(v, 'id', 'name', 'projectId', 'calendarId') && typeof (v as SlaRule).version === 'number'
  && record((v as SlaRule).budgets);
const isTicketSla = (v: unknown) => record(v) && Array.isArray(v.readable) && Array.isArray(v.writable) && typeof v.now === 'string';

export const listSlaCalendars = (api: ServerApi) => run(() => api.sla.GET('/sla/calendars'), listOf<SlaCalendar>(isSlaCalendar));
export const createSlaCalendar = (api: ServerApi, body: SlaCalendarRequest) =>
  run(() => api.sla.POST('/sla/calendars', { body }), one<SlaCalendar>(isSlaCalendar));
export const updateSlaCalendar = (api: ServerApi, id: string, version: number, body: SlaCalendarRequest) =>
  run(() => api.sla.PUT('/sla/calendars/{id}', { params: { path: { id }, ...ifMatch(`"${version}"`) }, body }), one<SlaCalendar>(isSlaCalendar));
export const listSlaRules = (api: ServerApi) => run(() => api.sla.GET('/sla/rules'), listOf<SlaRule>(isSlaRule));
export const readSlaOptions = (api: ServerApi) =>
  run(() => api.sla.GET('/sla/options'), one<SlaOptions>((v) => record(v) && Array.isArray(v.projects) && Array.isArray(v.customers) && Array.isArray(v.groups)));
export const createSlaRule = (api: ServerApi, body: SlaRuleRequest) => run(() => api.sla.POST('/sla/rules', { body }), one<SlaRule>(isSlaRule));
export const updateSlaRule = (api: ServerApi, id: string, version: number, body: SlaRuleRequest) =>
  run(() => api.sla.PUT('/sla/rules/{id}', { params: { path: { id }, ...ifMatch(`"${version}"`) }, body }), one<SlaRule>(isSlaRule));
export const removeSlaRule = (api: ServerApi, id: string, version: number) =>
  run(() => api.sla.DELETE('/sla/rules/{id}', { params: { path: { id }, ...ifMatch(`"${version}"`) } }), nothing);

const isSlaEscalation = (v: unknown) => hasStrings(v, 'projectId', 'projectKey', 'kind', 'groupId', 'groupName', 'thresholdAt', 'reachedAt')
  && typeof (v as SlaEscalation).number === 'number' && typeof (v as SlaEscalation).percent === 'number';
export const listSlaEscalations = (api: ServerApi) => run(() => api.sla.GET('/sla/escalations'), listOf<SlaEscalation>(isSlaEscalation));
export const readTicketSla = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.sla.GET('/projects/{projectId}/tickets/{number}/sla', { params: { path: { projectId, number } } }), one<TicketSla>(isTicketSla));
export const setTicketPriority = (api: ServerApi, projectId: string, number: number, priority: SlaPriority) =>
  run(() => api.sla.PUT('/projects/{projectId}/tickets/{number}/sla/priority', { params: { path: { projectId, number } }, body: { priority } }),
    one<TicketSla>(isTicketSla));

// ---------------------------------------------------------------- time entries (TASK-069)

export interface TimeFilter {
  readonly project?: string;
  readonly ticket?: number;
  readonly person?: string;
  readonly from?: string;
  readonly to?: string;
  readonly cancelled?: boolean;
  /** Only the own entries, even with time.read (TASK-092). */
  readonly mine?: boolean;
}
export interface TimeInput {
  readonly date: string;
  readonly minutes: number;
  readonly description: string;
  readonly ticketNumber: number | null;
}
const isTimeProject = (v: unknown) => hasStrings(v, 'projectId', 'key', 'name') && record((v as TimeProject).access);
const isTimeEntry = (v: unknown) => hasStrings(v, 'id', 'projectId', 'personId', 'date', 'description') && typeof (v as TimeEntry).minutes === 'number'
  && typeof (v as TimeEntry).version === 'number';
const isTimeDetail = (v: unknown) => record(v) && isTimeEntry(v.entry) && Array.isArray(v.revisions);
const isTimeList = (v: unknown) => record(v) && Array.isArray(v.entries) && v.entries.every(isTimeEntry) && typeof v.totalMinutes === 'number'
  && Array.isArray(v.perPerson) && Array.isArray(v.perTicket) && Array.isArray(v.perDate);
const timeQuery = (filter: TimeFilter) => Object.fromEntries(Object.entries(filter).filter(([, value]) => value !== undefined && value !== '' && value !== false));

export const listTimeProjects = (api: ServerApi) => run(() => api.time.GET('/time/projects'), listOf<TimeProject>(isTimeProject));
export const listTimePeople = (api: ServerApi, projectId: string) =>
  run(() => api.time.GET('/time/projects/{projectId}/people', { params: { path: { projectId } } }), listOf<string>((v) => typeof v === 'string'));
export const listTimeEntries = (api: ServerApi, filter: TimeFilter) =>
  run(() => api.time.GET('/time/entries', { params: { query: timeQuery(filter) } }), one<TimeEntryList>(isTimeList));
export const readTimeEntry = (api: ServerApi, id: string) =>
  run(() => api.time.GET('/time/entries/{id}', { params: { path: { id } } }), one<TimeEntryDetail>(isTimeDetail));
export const bookTime = (api: ServerApi, projectId: string, input: TimeInput, personId: string | null) =>
  run(() => api.time.POST('/time/projects/{projectId}/entries', { params: { path: { projectId } }, body: { ...input, personId } }),
    one<TimeEntryDetail>(isTimeDetail));
// Without a ticket number a correction keeps a ticket the caller may not see, unless removeHiddenTicket asks to drop it (TASK-092).
export const correctTime = (api: ServerApi, id: string, version: number, input: TimeInput, reason: string | null, removeHiddenTicket = false) =>
  run(() => api.time.PUT('/time/entries/{id}', { params: { path: { id }, ...ifMatch(`"${version}"`) },
    body: { ...input, reason, ...(removeHiddenTicket ? { removeHiddenTicket: true } : {}) } }),
    one<TimeEntryDetail>(isTimeDetail));
export const cancelTime = (api: ServerApi, id: string, version: number, reason: string | null) =>
  run(() => api.time.POST('/time/entries/{id}/cancel', { params: { path: { id }, ...ifMatch(`"${version}"`) }, body: { reason } }),
    one<TimeEntryDetail>(isTimeDetail));
// The export is a file to save; the browser fetches it with the session cookie like any other download.
export const timeExportHref = (filter: TimeFilter) => `/api/v1/time/export?${new URLSearchParams(
  Object.entries(timeQuery({ ...filter, cancelled: false, mine: false })).map(([key, value]) => [key, String(value)])).toString()}`;

// ---------------------------------------------------------------- internal notes at tickets (TASK-192)

const isTicketComment = (v: unknown) => hasStrings(v, 'id', 'authorId', 'createdAt', 'updatedAt') && typeof (v as TicketComment).version === 'number'
  && typeof (v as TicketComment).retracted === 'boolean' && typeof (v as TicketComment).changeable === 'boolean' && typeof (v as TicketComment).own === 'boolean'
  && typeof (v as TicketComment).edited === 'boolean' && ((v as TicketComment).body === null || typeof (v as TicketComment).body === 'string');
const isTicketCommentList = (v: unknown) => record(v) && Array.isArray(v.comments) && v.comments.every(isTicketComment) && typeof v.writable === 'boolean';
const isTicketCommentRevision = (v: unknown) => hasStrings(v, 'kind', 'occurredAt', 'actorId') && typeof (v as TicketCommentRevision).revision === 'number';

export const listTicketComments = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.comments.GET('/projects/{projectId}/tickets/{number}/comments', { params: { path: { projectId, number } } }), one<TicketCommentList>(isTicketCommentList));
export const addTicketComment = (api: ServerApi, projectId: string, number: number, body: string) =>
  run(() => api.comments.POST('/projects/{projectId}/tickets/{number}/comments', { params: { path: { projectId, number } }, body: { body } }), one<TicketComment>(isTicketComment));
export const editTicketComment = (api: ServerApi, projectId: string, number: number, id: string, version: number, body: string) =>
  run(() => api.comments.PUT('/projects/{projectId}/tickets/{number}/comments/{id}', { params: { path: { projectId, number, id }, ...ifMatch(`"${version}"`) }, body: { body } }),
    one<TicketComment>(isTicketComment));
export const retractTicketComment = (api: ServerApi, projectId: string, number: number, id: string, version: number) =>
  run(() => api.comments.POST('/projects/{projectId}/tickets/{number}/comments/{id}/retract', { params: { path: { projectId, number, id }, ...ifMatch(`"${version}"`) } }),
    one<TicketComment>(isTicketComment));
export const listTicketCommentRevisions = (api: ServerApi, projectId: string, number: number, id: string) =>
  run(() => api.comments.GET('/projects/{projectId}/tickets/{number}/comments/{id}/revisions', { params: { path: { projectId, number, id } } }),
    listOf<TicketCommentRevision>(isTicketCommentRevision));

// ---------------------------------------------------------------- wiki (TASK-093)

const isWikiAccess = (v: unknown) => record(v) && typeof v.read === 'boolean' && typeof v.edit === 'boolean' && typeof v.publish === 'boolean';
const isWikiProject = (v: unknown) => hasStrings(v, 'projectId', 'key', 'name') && isWikiAccess((v as WikiProject).access);
const isWikiTreeItem = (v: unknown) => hasStrings(v, 'id', 'title') && typeof (v as WikiTreeItem).published === 'boolean'
  && typeof (v as WikiTreeItem).version === 'number';
const isWikiTree = (v: unknown) => record(v) && isWikiAccess(v.access) && Array.isArray(v.pages) && v.pages.every(isWikiTreeItem);
const isWikiDocument = (v: unknown) => record(v) && v.type === 'doc';
const isWikiPage = (v: unknown) => hasStrings(v, 'id', 'projectId', 'language') && typeof (v as WikiPage).version === 'number'
  && isWikiAccess((v as WikiPage).access) && Array.isArray((v as WikiPage).path)
  && ((v as WikiPage).published === null || hasStrings((v as WikiPage).published, 'title', 'html'))
  && ((v as WikiPage).draft === null || (hasStrings((v as WikiPage).draft, 'title', 'html') && isWikiDocument((v as WikiPage).draft?.content)));
const isWikiHistory = (v: unknown) => record(v) && Array.isArray(v.revisions) && Array.isArray(v.events) && typeof v.draftRevision === 'number';
const isWikiRevision = (v: unknown) => hasStrings(v, 'title', 'html') && isWikiDocument((v as WikiRevisionContent).content);
const isWikiImage = (v: unknown) => hasStrings(v, 'id', 'src', 'mediaType');

export type WikiLanguage = WikiTypes['schemas']['Language'];

export const listWikiProjects = (api: ServerApi) => run(() => api.wiki.GET('/wiki/projects'), listOf<WikiProject>(isWikiProject));
export const readWikiTree = (api: ServerApi, projectId: string, language: WikiLanguage, archived = false) =>
  run(() => api.wiki.GET('/wiki/projects/{projectId}/pages', { params: { path: { projectId }, query: { archived, language } } }), one<WikiTree>(isWikiTree));
export const createWikiPage = (api: ServerApi, projectId: string, title: string, parentId: string | null, language: WikiLanguage) =>
  run(() => api.wiki.POST('/wiki/projects/{projectId}/pages', { params: { path: { projectId } }, body: { title, parentId, content: null, language } }),
    one<WikiPage>(isWikiPage));
export const readWikiPage = (api: ServerApi, pageId: string, language: WikiLanguage) =>
  run(() => api.wiki.GET('/wiki/pages/{pageId}', { params: { path: { pageId }, query: { language } } }), one<WikiPage>(isWikiPage));
// The draft of one language is saved on the basis of the revision the editor started from; a newer draft answers 412.
export const saveWikiDraft = (api: ServerApi, pageId: string, language: WikiLanguage, revision: number, title: string, content: WikiDocument,
  sourceRevision: number | null = null) =>
  run(() => api.wiki.PUT('/wiki/pages/{pageId}/draft', { params: { path: { pageId }, query: { language }, ...ifMatch(`"${revision}"`) },
    body: sourceRevision === null ? { title, content } : { title, content, sourceRevision } }), one<WikiPage>(isWikiPage));
export const publishWikiPage = (api: ServerApi, pageId: string, language: WikiLanguage, revision: number) =>
  run(() => api.wiki.POST('/wiki/pages/{pageId}/publish', { params: { path: { pageId }, query: { language }, ...ifMatch(`"${revision}"`) }, body: { revision } }),
    one<WikiPage>(isWikiPage));
export const withdrawWikiPage = (api: ServerApi, pageId: string, language: WikiLanguage) =>
  run(() => api.wiki.POST('/wiki/pages/{pageId}/withdraw', { params: { path: { pageId }, query: { language } } }), one<WikiPage>(isWikiPage));
export const addWikiLanguage = (api: ServerApi, pageId: string, language: WikiLanguage) =>
  run(() => api.wiki.POST('/wiki/pages/{pageId}/languages', { params: { path: { pageId } }, body: { language } }), one<WikiPage>(isWikiPage));
export const readWikiHistory = (api: ServerApi, pageId: string, language: WikiLanguage) =>
  run(() => api.wiki.GET('/wiki/pages/{pageId}/history', { params: { path: { pageId }, query: { language } } }), one<WikiHistory>(isWikiHistory));
export const readWikiRevision = (api: ServerApi, pageId: string, language: WikiLanguage, revision: number) =>
  run(() => api.wiki.GET('/wiki/pages/{pageId}/revisions/{revision}', { params: { path: { pageId, revision }, query: { language } } }),
    one<WikiRevisionContent>(isWikiRevision));
export const restoreWikiRevision = (api: ServerApi, pageId: string, language: WikiLanguage, revision: number, draft: number) =>
  run(() => api.wiki.POST('/wiki/pages/{pageId}/revisions/{revision}/restore', { params: { path: { pageId, revision }, query: { language },
    ...ifMatch(`"${draft}"`) } }), one<WikiPage>(isWikiPage));
export const moveWikiPage = (api: ServerApi, pageId: string, language: WikiLanguage, version: number, parentId: string | null) =>
  run(() => api.wiki.PUT('/wiki/pages/{pageId}/parent', { params: { path: { pageId }, query: { language } }, body: { parentId, version } }),
    one<WikiPage>(isWikiPage));
export const archiveWikiPage = (api: ServerApi, pageId: string, language: WikiLanguage, version: number) =>
  run(() => api.wiki.POST('/wiki/pages/{pageId}/archive', { params: { path: { pageId }, query: { language } }, body: { version } }),
    one<WikiPage>(isWikiPage));
export const unarchiveWikiPage = (api: ServerApi, pageId: string, language: WikiLanguage, version: number) =>
  run(() => api.wiki.POST('/wiki/pages/{pageId}/unarchive', { params: { path: { pageId }, query: { language } }, body: { version } }),
    one<WikiPage>(isWikiPage));
export const uploadWikiImage = (api: ServerApi, pageId: string, file: Blob) =>
  run(() => api.wiki.POST('/wiki/pages/{pageId}/images', {
    params: { path: { pageId } },
    body: file as unknown as string,
    bodySerializer: (body) => body as unknown as BodyInit,
    headers: { 'Content-Type': 'application/octet-stream' },
  }), one<WikiImage>(isWikiImage));

// ---------------------------------------------------------------- mail template (TASK-082)

const isMailLanguage = (v: unknown) => hasStrings(v, 'greeting', 'signature', 'footer') && typeof (v as { stored?: unknown }).stored === 'boolean';
const isMailTemplate = (v: unknown) => record(v) && isMailLanguage(v.de) && isMailLanguage(v.en) && Array.isArray(v.placeholders)
  && typeof v.version === 'number';
export const readMailTemplate = (api: ServerApi) => run(() => api.appearance.GET('/appearance/mail-template'), one<MailTemplate>(isMailTemplate));
export const saveMailTemplate = (api: ServerApi, etag: string, applicationUrl: string | null, de: MailTexts, en: MailTexts) =>
  run(() => api.appearance.PUT('/appearance/mail-template', { params: ifMatch(etag), body: { applicationUrl, de, en } }), one<MailTemplate>(isMailTemplate));
export const resetMailTemplate = (api: ServerApi, etag: string) =>
  run(() => api.appearance.DELETE('/appearance/mail-template', { params: ifMatch(etag) }), one<MailTemplate>(isMailTemplate));
export const previewMailTemplate = (api: ServerApi, body: { language: 'de' | 'en'; applicationUrl: string | null; texts: MailTexts; name?: string; accentColor?: string }) =>
  run(() => api.appearance.POST('/appearance/mail-template/preview', { body }), one<MailPreview>(isMail));

// ---------------------------------------------------------------- requirements (TASK-096)

export type RequirementProject = RequirementTypes['schemas']['RequirementProject'];
export type RequirementAccess = RequirementTypes['schemas']['Access'];
export type Requirement = RequirementTypes['schemas']['Requirement'];
export type RequirementItem = RequirementTypes['schemas']['RequirementItem'];
export type RequirementList = RequirementTypes['schemas']['RequirementList'];
export type RequirementStatus = RequirementTypes['schemas']['Status'];
export type RequirementPriority = RequirementTypes['schemas']['Priority'];
export type RequirementCriterion = RequirementTypes['schemas']['Criterion'];
export type RequirementHistory = RequirementTypes['schemas']['History'];
export type RequirementEvent = RequirementTypes['schemas']['Event'];
export type RequirementRevision = RequirementTypes['schemas']['Revision'];
export type RequirementContent = RequirementTypes['schemas']['Content'];
export type RequirementInput = RequirementTypes['schemas']['RequirementInput'];
export interface RequirementFilter {
  readonly status: RequirementStatus | null;
  readonly priority: RequirementPriority | null;
  readonly owner: string | null;
  readonly text: string | null;
}

const isRequirementAccess = (v: unknown) => record(v) && typeof v.read === 'boolean' && typeof v.edit === 'boolean' && typeof v.approve === 'boolean'
  && Array.isArray(v.readableFields) && Array.isArray(v.writableFields);
const isRequirementProject = (v: unknown) => hasStrings(v, 'projectId', 'key', 'name') && isRequirementAccess((v as RequirementProject).access);
const isRequirementContent = (v: unknown) => record(v) && (v.criteria === null || Array.isArray(v.criteria));
const isRequirement = (v: unknown) => hasStrings(v, 'id', 'projectId', 'key', 'status') && typeof (v as Requirement).version === 'number'
  && typeof (v as Requirement).revision === 'number' && isRequirementAccess((v as Requirement).access)
  && isRequirementContent((v as Requirement).content) && Array.isArray((v as Requirement).editors);
const isRequirementItem = (v: unknown) => hasStrings(v, 'id', 'key', 'status') && typeof (v as RequirementItem).number === 'number';
const isRequirementList = (v: unknown) => record(v) && isRequirementAccess(v.access) && Array.isArray(v.items) && v.items.every(isRequirementItem)
  && (v.nextAfter === null || typeof v.nextAfter === 'number');
const isRequirementHistory = (v: unknown) => record(v) && Array.isArray(v.revisions) && Array.isArray(v.events);
const isRequirementRevision = (v: unknown) => record(v) && typeof v.revision === 'number' && isRequirementContent(v.content);
const versionTag = (version: number) => `"${version}"`;

export const REQUIREMENT_PAGE = 50;
export const listRequirementProjects = (api: ServerApi) =>
  run(() => api.requirements.GET('/requirements/projects'), listOf<RequirementProject>(isRequirementProject));
export const listRequirements = (api: ServerApi, projectId: string, filter: RequirementFilter, after = 0) =>
  run(() => api.requirements.GET('/requirements/projects/{projectId}/requirements', { params: { path: { projectId }, query: {
    ...(filter.status === null ? {} : { status: filter.status }), ...(filter.priority === null ? {} : { priority: filter.priority }),
    ...(filter.owner === null ? {} : { owner: filter.owner }), ...(filter.text === null ? {} : { text: filter.text }),
    after, limit: REQUIREMENT_PAGE } } }), one<RequirementList>(isRequirementList));
export const listRequirementOwners = (api: ServerApi, projectId: string) =>
  run(() => api.requirements.GET('/requirements/projects/{projectId}/owners', { params: { path: { projectId } } }),
    listOf<string>((item) => typeof item === 'string'));
export const createRequirement = (api: ServerApi, projectId: string, body: RequirementInput) =>
  run(() => api.requirements.POST('/requirements/projects/{projectId}/requirements', { params: { path: { projectId } }, body }),
    one<Requirement>(isRequirement));
export const readRequirement = (api: ServerApi, id: string) =>
  run(() => api.requirements.GET('/requirements/{requirementId}', { params: { path: { requirementId: id } } }), one<Requirement>(isRequirement));
// Every change names the version it builds on; a newer version answers 412.
export const updateRequirement = (api: ServerApi, id: string, version: number, body: RequirementInput) =>
  run(() => api.requirements.PATCH('/requirements/{requirementId}', { params: { path: { requirementId: id }, ...ifMatch(versionTag(version)) }, body }),
    one<Requirement>(isRequirement));
export const submitRequirement = (api: ServerApi, id: string, version: number) =>
  run(() => api.requirements.POST('/requirements/{requirementId}/submit', { params: { path: { requirementId: id }, ...ifMatch(versionTag(version)) } }),
    one<Requirement>(isRequirement));
// The approval names exactly the revision the dialog showed.
export const approveRequirement = (api: ServerApi, id: string, version: number, revision: number) =>
  run(() => api.requirements.POST('/requirements/{requirementId}/approve', { params: { path: { requirementId: id }, ...ifMatch(versionTag(version)) },
    body: { revision } }), one<Requirement>(isRequirement));
export const returnRequirement = (api: ServerApi, id: string, version: number, reason: string) =>
  run(() => api.requirements.POST('/requirements/{requirementId}/return', { params: { path: { requirementId: id }, ...ifMatch(versionTag(version)) },
    body: { reason } }), one<Requirement>(isRequirement));
export const discardRequirement = (api: ServerApi, id: string, version: number, reason: string | null) =>
  run(() => api.requirements.POST('/requirements/{requirementId}/discard', { params: { path: { requirementId: id }, ...ifMatch(versionTag(version)) },
    body: { reason } }), one<Requirement>(isRequirement));
export const restoreRequirement = (api: ServerApi, id: string, version: number) =>
  run(() => api.requirements.POST('/requirements/{requirementId}/restore', { params: { path: { requirementId: id }, ...ifMatch(versionTag(version)) } }),
    one<Requirement>(isRequirement));
export const readRequirementHistory = (api: ServerApi, id: string, language?: 'de' | 'en') =>
  run(() => api.requirements.GET('/requirements/{requirementId}/history', { params: { path: { requirementId: id },
    query: language === undefined ? {} : { language } } }), one<RequirementHistory>(isRequirementHistory));
export const readRequirementRevision = (api: ServerApi, id: string, revision: number) =>
  run(() => api.requirements.GET('/requirements/{requirementId}/revisions/{revision}', { params: { path: { requirementId: id, revision } } }),
    one<RequirementRevision>(isRequirementRevision))

// ---------------------------------------------------------------- requirement links (TASK-097)

export type RequirementLinks = RequirementTypes['schemas']['Links'];
export type RequirementTicketLink = RequirementTypes['schemas']['TicketLink'];
export type RequirementPageLink = RequirementTypes['schemas']['PageLink'];
export type TicketRequirements = RequirementTypes['schemas']['TicketRequirements'];
export type TicketRequirement = RequirementTypes['schemas']['TicketRequirement'];
type LinkLanguage = 'de' | 'en';

const isRequirementLinks = (v: unknown) => hasStrings(v, 'requirementId') && typeof (v as RequirementLinks).edit === 'boolean'
  && Array.isArray((v as RequirementLinks).tickets) && Array.isArray((v as RequirementLinks).pages) && record((v as RequirementLinks).summary);
const isTicketRequirements = (v: unknown) => hasStrings(v, 'ticketId') && typeof (v as TicketRequirements).read === 'boolean'
  && Array.isArray((v as TicketRequirements).requirements);

export const readRequirementLinks = (api: ServerApi, id: string, language: LinkLanguage) =>
  run(() => api.requirements.GET('/requirements/{requirementId}/links', { params: { path: { requirementId: id }, query: { language } } }),
    one<RequirementLinks>(isRequirementLinks));
// A link names no version; it never changes the version of the requirement or of the ticket.
export const linkRequirementTicket = (api: ServerApi, id: string, number: number, language: LinkLanguage) =>
  run(() => api.requirements.POST('/requirements/{requirementId}/tickets', { params: { path: { requirementId: id }, query: { language } },
    body: { number } }), one<RequirementLinks>(isRequirementLinks));
export const switchRequirementTicket = (api: ServerApi, id: string, number: number, revision: number, language: LinkLanguage) =>
  run(() => api.requirements.POST('/requirements/{requirementId}/tickets/{number}/switch', { params: { path: { requirementId: id, number },
    query: { language } }, body: { revision } }), one<RequirementLinks>(isRequirementLinks));
export const unlinkRequirementTicket = (api: ServerApi, id: string, number: number, language: LinkLanguage) =>
  run(() => api.requirements.DELETE('/requirements/{requirementId}/tickets/{number}', { params: { path: { requirementId: id, number },
    query: { language } } }), one<RequirementLinks>(isRequirementLinks));
export const linkRequirementPage = (api: ServerApi, id: string, pageId: string, language: LinkLanguage) =>
  run(() => api.requirements.POST('/requirements/{requirementId}/pages', { params: { path: { requirementId: id }, query: { language } },
    body: { pageId } }), one<RequirementLinks>(isRequirementLinks));
export const unlinkRequirementPage = (api: ServerApi, id: string, pageId: string, language: LinkLanguage) =>
  run(() => api.requirements.DELETE('/requirements/{requirementId}/pages/{pageId}', { params: { path: { requirementId: id, pageId },
    query: { language } } }), one<RequirementLinks>(isRequirementLinks));
export const readTicketRequirements = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.requirements.GET('/requirements/projects/{projectId}/tickets/{number}', { params: { path: { projectId, number } } }),
    one<TicketRequirements>(isTicketRequirements));;

// ---------------------------------------------------------------- relations of tickets (TASK-193)

export type RelationDirection = RelationTypes['schemas']['Direction'];
export type RelationTicket = RelationTypes['schemas']['Ticket'];
export type TicketRelation = RelationTypes['schemas']['Relation'];
export type TicketPageLink = RelationTypes['schemas']['Page'];
export type TicketRelations = RelationTypes['schemas']['TicketRelations'];
export type PageTickets = RelationTypes['schemas']['PageTickets'];

const isTicketRelations = (v: unknown) => hasStrings(v, 'ticketId') && typeof (v as TicketRelations).read === 'boolean'
  && Array.isArray((v as TicketRelations).relations) && Array.isArray((v as TicketRelations).pages);
const isPageTickets = (v: unknown) => hasStrings(v, 'pageId') && Array.isArray((v as PageTickets).tickets);

export const readTicketRelations = (api: ServerApi, projectId: string, number: number, language: LinkLanguage) =>
  run(() => api.relations.GET('/relations/projects/{projectId}/tickets/{number}', { params: { path: { projectId, number }, query: { language } } }),
    one<TicketRelations>(isTicketRelations));
// A relation names no version; it never changes the version of either ticket, only both histories.
export const addTicketRelation = (api: ServerApi, projectId: string, number: number, kind: RelationDirection, ticketId: string, language: LinkLanguage) =>
  run(() => api.relations.POST('/relations/projects/{projectId}/tickets/{number}', { params: { path: { projectId, number }, query: { language } },
    body: { kind, ticketId } }), one<TicketRelations>(isTicketRelations));
export const removeTicketRelation = (api: ServerApi, projectId: string, number: number, relationId: string, language: LinkLanguage) =>
  run(() => api.relations.DELETE('/relations/projects/{projectId}/tickets/{number}/{relationId}', { params: { path: { projectId, number, relationId },
    query: { language } } }), one<TicketRelations>(isTicketRelations));
export const linkTicketPage = (api: ServerApi, projectId: string, number: number, pageId: string, language: LinkLanguage) =>
  run(() => api.relations.POST('/relations/projects/{projectId}/tickets/{number}/pages', { params: { path: { projectId, number }, query: { language } },
    body: { pageId } }), one<TicketRelations>(isTicketRelations));
export const unlinkTicketPage = (api: ServerApi, projectId: string, number: number, pageId: string, language: LinkLanguage) =>
  run(() => api.relations.DELETE('/relations/projects/{projectId}/tickets/{number}/pages/{pageId}', { params: { path: { projectId, number, pageId },
    query: { language } } }), one<TicketRelations>(isTicketRelations));
export const readPageTickets = (api: ServerApi, pageId: string) =>
  run(() => api.relations.GET('/relations/pages/{pageId}/tickets', { params: { path: { pageId } } }), one<PageTickets>(isPageTickets));

// ---------------------------------------------------------------- Git (TASK-111)

export type GitStatus = GitTypes['schemas']['Status'];
export type GitProvider = GitTypes['schemas']['Provider'];
export type GitAdminProvider = GitTypes['schemas']['AdminProvider'];
export type GitProviderRequest = GitTypes['schemas']['ProviderRequest'];
export type GitRepository = GitTypes['schemas']['Repository'];
export type GitRelease = GitTypes['schemas']['Release'];
export type GitKind = GitTypes['schemas']['Kind'];
export interface GitCheck { readonly ok: boolean; readonly code?: string | null; readonly version?: string | null }
export interface GitReleases { readonly repositories: GitRelease[]; readonly manageable: boolean }

const isGitStatus = (v: unknown) => record(v) && typeof v.secretKey === 'boolean' && typeof v.manage === 'boolean';
const isGitProvider = (v: unknown) => hasStrings(v, 'id', 'kind', 'name', 'baseUrl', 'connection');
const isGitAdminProvider = (v: unknown) => hasStrings(v, 'id', 'kind', 'name', 'baseUrl', 'clientId') && typeof (v as GitAdminProvider).version === 'number'
  && typeof (v as GitAdminProvider).secretSet === 'boolean';
const isGitRepository = (v: unknown) => hasStrings(v, 'externalId', 'name', 'path');
const isGitRelease = (v: unknown) => hasStrings(v, 'id', 'providerId', 'externalId') && typeof (v as GitRelease).available === 'boolean'
  && ((v as GitRelease).repository === null || isGitRepository((v as GitRelease).repository));
const isGitReleases = (v: unknown) => record(v) && Array.isArray(v.repositories) && v.repositories.every(isGitRelease) && typeof v.manageable === 'boolean';

export const readGitStatus = (api: ServerApi) => run(() => api.git.GET('/git/status'), one<GitStatus>(isGitStatus));
export const listGitProviders = (api: ServerApi) => run(() => api.git.GET('/git/providers'), listOf<GitProvider>(isGitProvider));
export const connectGitProvider = (api: ServerApi, id: string) =>
  run(() => api.git.POST('/git/providers/{id}/connect', { params: { path: { id } } }), one<{ authorizeUrl: string }>((v) => hasStrings(v, 'authorizeUrl')));
export const disconnectGitProvider = (api: ServerApi, id: string) =>
  run(() => api.git.DELETE('/git/providers/{id}/connection', { params: { path: { id } } }), nothing);
export const listGitAdminProviders = (api: ServerApi) => run(() => api.git.GET('/git/admin/providers'), listOf<GitAdminProvider>(isGitAdminProvider));
export const createGitProvider = (api: ServerApi, body: GitProviderRequest) =>
  run(() => api.git.POST('/git/admin/providers', { body }), one<GitAdminProvider>(isGitAdminProvider));
export const updateGitProvider = (api: ServerApi, id: string, version: number, body: GitProviderRequest) =>
  run(() => api.git.PUT('/git/admin/providers/{id}', { params: { path: { id }, ...ifMatch(`"${version}"`) }, body }), one<GitAdminProvider>(isGitAdminProvider));
export const removeGitProvider = (api: ServerApi, id: string, version: number) =>
  run(() => api.git.DELETE('/git/admin/providers/{id}', { params: { path: { id }, ...ifMatch(`"${version}"`) } }), nothing);
export const checkGitProvider = (api: ServerApi, id: string) =>
  run(() => api.git.POST('/git/admin/providers/{id}/check', { params: { path: { id } } }), one<GitCheck>((v) => record(v) && typeof v.ok === 'boolean'));
export const listGitReleases = (api: ServerApi, projectId: string) =>
  run(() => api.git.GET('/projects/{projectId}/git/repositories', { params: { path: { projectId } } }), one<GitReleases>(isGitReleases));
export const listGitCandidates = (api: ServerApi, projectId: string, provider: string, q: string) =>
  run(() => api.git.GET('/projects/{projectId}/git/candidates', { params: { path: { projectId }, query: { provider, ...(q === '' ? {} : { q }) } } }),
    listOf<GitRepository>(isGitRepository));
export const releaseGitRepository = (api: ServerApi, projectId: string, providerId: string, externalId: string) =>
  run(() => api.git.POST('/projects/{projectId}/git/repositories', { params: { path: { projectId } }, body: { providerId, externalId } }),
    one<GitRelease>((v) => hasStrings(v, 'id', 'providerId', 'externalId')));
export const withdrawGitRepository = (api: ServerApi, projectId: string, releaseId: string) =>
  run(() => api.git.DELETE('/projects/{projectId}/git/repositories/{releaseId}', { params: { path: { projectId, releaseId } } }), nothing);

// ---------------------------------------------------------------- Git links (TASK-112)

export type GitLink = GitTypes['schemas']['Link'];
export type GitChoice = GitTypes['schemas']['Choice'];
export type GitObjectKind = GitTypes['schemas']['ObjectKind'];
export interface GitLinks { readonly readable: boolean; readonly writable: boolean; readonly links: GitLink[] }
// A ticket by project and number or a requirement by its identifier.
export type GitTarget = { readonly kind: 'ticket'; readonly projectId: string; readonly number: number } | { readonly kind: 'requirement'; readonly id: string };
export type GitLinkRequest = { readonly url: string } | { readonly releaseId: string; readonly kind: GitObjectKind; readonly key: string };

// An unavailable link carries its kind only, and a removal key only for writers (TASK-114).
const isGitLink = (v: unknown) => hasStrings(v, 'kind') && typeof (v as GitLink).available === 'boolean'
  && ((v as GitLink).key === null || typeof (v as GitLink).key === 'string');
const isGitLinks = (v: unknown) => record(v) && typeof v.readable === 'boolean' && typeof v.writable === 'boolean' && Array.isArray(v.links)
  && v.links.every(isGitLink);
const isGitChoice = (v: unknown) => hasStrings(v, 'releaseId', 'providerId') && record((v as GitChoice).repository);

export const listGitLinks = (api: ServerApi, target: GitTarget, refresh: boolean) => {
  const query = refresh ? { refresh: true } : {};
  return target.kind === 'ticket'
    ? run(() => api.git.GET('/projects/{projectId}/tickets/{number}/git', { params: { path: { projectId: target.projectId, number: target.number }, query } }),
      one<GitLinks>(isGitLinks))
    : run(() => api.git.GET('/requirements/{id}/git', { params: { path: { id: target.id }, query } }), one<GitLinks>(isGitLinks));
};
export const listGitChoices = (api: ServerApi, target: GitTarget) => (target.kind === 'ticket'
  ? run(() => api.git.GET('/projects/{projectId}/tickets/{number}/git/choices', { params: { path: { projectId: target.projectId, number: target.number } } }),
    listOf<GitChoice>(isGitChoice))
  : run(() => api.git.GET('/requirements/{id}/git/choices', { params: { path: { id: target.id } } }), listOf<GitChoice>(isGitChoice)));
export const linkGit = (api: ServerApi, target: GitTarget, body: GitLinkRequest) => (target.kind === 'ticket'
  ? run(() => api.git.POST('/projects/{projectId}/tickets/{number}/git', { params: { path: { projectId: target.projectId, number: target.number } }, body }),
    one<GitLink>(isGitLink))
  : run(() => api.git.POST('/requirements/{id}/git', { params: { path: { id: target.id } }, body }), one<GitLink>(isGitLink)));
export const unlinkGit = (api: ServerApi, target: GitTarget, key: string) => (target.kind === 'ticket'
  ? run(() => api.git.DELETE('/projects/{projectId}/tickets/{number}/git/{key}',
    { params: { path: { projectId: target.projectId, number: target.number, key } } }), nothing)
  : run(() => api.git.DELETE('/requirements/{id}/git/{key}', { params: { path: { id: target.id, key } } }), nothing));

// ---------------------------------------------------------------- AI foundation (TASK-125)

export type AiUseCase = AiTypes['schemas']['AiUseCase'];
export type AiStatus = AiTypes['schemas']['AiStatus'];
export type AiRun = AiTypes['schemas']['AiRun'];
export type AiProvider = AiTypes['schemas']['AiProvider'];
export type AiProviderInput = AiTypes['schemas']['AiProviderInput'];
export type AiModel = AiTypes['schemas']['AiModel'];
export type AiModelInput = AiTypes['schemas']['AiModelInput'];
export type AiCheck = AiTypes['schemas']['AiCheck'];
export type AiAssignment = AiTypes['schemas']['AiAssignment'];
export type AiLimits = AiTypes['schemas']['AiLimits'];
export type AiSkill = AiTypes['schemas']['AiSkill'];
export type AiUsage = AiTypes['schemas']['AiUsage'];
export type AiLanguage = 'de' | 'en';
export interface AiRecords { readonly runs: AiRun[]; readonly next: string | null }
export const AI_USE_CASES: readonly AiUseCase[] = ['ticket_summary', 'reply_draft', 'requirement_review', 'wiki_revision'];

const isAiStatus = (v: unknown) => record(v) && typeof v.secretKey === 'boolean' && typeof v.manage === 'boolean' && Array.isArray(v.useCases)
  && record(v.today);
const isAiRun = (v: unknown) => hasStrings(v, 'id', 'kind', 'useCase', 'state', 'startedAt');
const isAiProvider = (v: unknown) => hasStrings(v, 'id', 'kind', 'name', 'baseUrl', 'dataPath') && typeof (v as AiProvider).version === 'number'
  && typeof (v as AiProvider).keySet === 'boolean';
const isAiModel = (v: unknown) => hasStrings(v, 'id', 'providerId', 'name', 'modelKey') && typeof (v as AiModel).version === 'number';
const isAiCheck = (v: unknown) => record(v) && typeof v.ok === 'boolean';
const isAiAssignment = (v: unknown) => hasStrings(v, 'useCase') && typeof (v as AiAssignment).version === 'number';
const isAiLimits = (v: unknown) => record(v) && typeof v.personDaily === 'number' && typeof v.companyDaily === 'number';
const isAiSkill = (v: unknown) => hasStrings(v, 'useCase', 'language', 'draftTag') && record((v as AiSkill).applied) && Array.isArray((v as AiSkill).versions);
const isAiUsage = (v: unknown) => hasStrings(v, 'day', 'useCase') && typeof (v as AiUsage).runs === 'number';
const isAiRecords = (v: unknown) => record(v) && Array.isArray(v.runs) && v.runs.every(isAiRun);
const skillPath = (useCase: AiUseCase, language: AiLanguage) => ({ path: { useCase, language } });

export const readAiStatus = (api: ServerApi) => run(() => api.ai.GET('/ai/status'), one<AiStatus>(isAiStatus));
export const readAiRun = (api: ServerApi, runId: string) => run(() => api.ai.GET('/ai/runs/{runId}', { params: { path: { runId } } }), one<AiRun>(isAiRun));
export const cancelAiRun = (api: ServerApi, runId: string) => run(() => api.ai.DELETE('/ai/runs/{runId}', { params: { path: { runId } } }), one<AiRun>(isAiRun));
export const listAiProviders = (api: ServerApi) => run(() => api.ai.GET('/ai/admin/providers'), listOf<AiProvider>(isAiProvider));
export const createAiProvider = (api: ServerApi, body: AiProviderInput) =>
  run(() => api.ai.POST('/ai/admin/providers', { body }), one<AiProvider>(isAiProvider));
export const updateAiProvider = (api: ServerApi, providerId: string, version: number, body: AiProviderInput) =>
  run(() => api.ai.PUT('/ai/admin/providers/{providerId}', { params: { path: { providerId }, ...ifMatch(`"${version}"`) }, body }), one<AiProvider>(isAiProvider));
export const removeAiProvider = (api: ServerApi, providerId: string, version: number) =>
  run(() => api.ai.DELETE('/ai/admin/providers/{providerId}', { params: { path: { providerId }, ...ifMatch(`"${version}"`) } }), nothing);
export const checkAiProvider = (api: ServerApi, providerId: string) =>
  run(() => api.ai.POST('/ai/admin/providers/{providerId}/check', { params: { path: { providerId } } }), one<AiCheck>(isAiCheck));
export const listAiModels = (api: ServerApi) => run(() => api.ai.GET('/ai/admin/models'), listOf<AiModel>(isAiModel));
export const createAiModel = (api: ServerApi, body: AiModelInput) => run(() => api.ai.POST('/ai/admin/models', { body }), one<AiModel>(isAiModel));
export const updateAiModel = (api: ServerApi, modelId: string, version: number, body: AiModelInput) =>
  run(() => api.ai.PUT('/ai/admin/models/{modelId}', { params: { path: { modelId }, ...ifMatch(`"${version}"`) }, body }), one<AiModel>(isAiModel));
export const removeAiModel = (api: ServerApi, modelId: string, version: number) =>
  run(() => api.ai.DELETE('/ai/admin/models/{modelId}', { params: { path: { modelId }, ...ifMatch(`"${version}"`) } }), nothing);
export const checkAiModel = (api: ServerApi, modelId: string) =>
  run(() => api.ai.POST('/ai/admin/models/{modelId}/check', { params: { path: { modelId } } }), one<AiCheck>(isAiCheck));
export const listAiAssignments = (api: ServerApi) => run(() => api.ai.GET('/ai/admin/assignments'), listOf<AiAssignment>(isAiAssignment));
export const saveAiAssignment = (api: ServerApi, useCase: AiUseCase, version: number, modelId: string | null, enabled: boolean) =>
  run(() => api.ai.PUT('/ai/admin/assignments/{useCase}', { params: { path: { useCase }, ...ifMatch(`"${version}"`) }, body: { modelId, enabled } }),
    one<AiAssignment>(isAiAssignment));
export const readAiLimits = (api: ServerApi) => run(() => api.ai.GET('/ai/admin/limits'), one<AiLimits>(isAiLimits));
export const saveAiLimits = (api: ServerApi, etag: string, personDaily: number, companyDaily: number) =>
  run(() => api.ai.PUT('/ai/admin/limits', { params: ifMatch(etag), body: { personDaily, companyDaily } }), one<AiLimits>(isAiLimits));
export const listAiSkills = (api: ServerApi) => run(() => api.ai.GET('/ai/admin/skills'), listOf<AiSkill>(isAiSkill));
export const readAiSkill = (api: ServerApi, useCase: AiUseCase, language: AiLanguage) =>
  run(() => api.ai.GET('/ai/admin/skills/{useCase}/{language}', { params: skillPath(useCase, language) }), one<AiSkill>(isAiSkill));
export const saveAiSkillDraft = (api: ServerApi, useCase: AiUseCase, language: AiLanguage, etag: string, name: string, content: string) =>
  run(() => api.ai.PUT('/ai/admin/skills/{useCase}/{language}/draft', { params: { ...skillPath(useCase, language), ...ifMatch(etag) }, body: { name, content } }),
    one<AiSkill>(isAiSkill));
export const discardAiSkillDraft = (api: ServerApi, useCase: AiUseCase, language: AiLanguage, etag: string) =>
  run(() => api.ai.DELETE('/ai/admin/skills/{useCase}/{language}/draft', { params: { ...skillPath(useCase, language), ...ifMatch(etag) } }), one<AiSkill>(isAiSkill));
export const activateAiSkill = (api: ServerApi, useCase: AiUseCase, language: AiLanguage, etag: string) =>
  run(() => api.ai.POST('/ai/admin/skills/{useCase}/{language}/activate', { params: { ...skillPath(useCase, language), ...ifMatch(etag) } }), one<AiSkill>(isAiSkill));
export const restoreAiSkill = (api: ServerApi, useCase: AiUseCase, language: AiLanguage) =>
  run(() => api.ai.POST('/ai/admin/skills/{useCase}/{language}/restore', { params: skillPath(useCase, language) }), one<AiSkill>(isAiSkill));
export const trialAiSkill = (api: ServerApi, useCase: AiUseCase, language: AiLanguage, sample: string, goal: string | null) =>
  run(() => api.ai.POST('/ai/admin/skills/{useCase}/{language}/trial', { params: skillPath(useCase, language), body: { sample, goal } }),
    one<{ runId: string }>((v) => hasStrings(v, 'runId')));
export const readAiUsage = (api: ServerApi, days: number) =>
  run(() => api.ai.GET('/ai/admin/usage', { params: { query: { days } } }), listOf<AiUsage>(isAiUsage));
export const listAiRuns = (api: ServerApi, before: string | null) =>
  run(() => api.ai.GET('/ai/admin/runs', { params: { query: before === null ? { limit: 50 } : { before, limit: 50 } } }), one<AiRecords>(isAiRecords));

// ---------------------------------------------------------------- AI at the ticket (TASK-126)

export type AssistOptions = AssistTypes['schemas']['AssistOptions'];
export type AssistStarted = AssistTypes['schemas']['AssistStarted'];
export type AssistSource = AssistTypes['schemas']['AssistSource'];
export type AssistChannel = 'mail' | 'portal';
const isAssistOptions = (v: unknown) => record(v) && typeof v.summary === 'boolean' && typeof v.replyDraft === 'boolean';
const isAssistStarted = (v: unknown) => hasStrings(v, 'runId', 'language') && Array.isArray((v as AssistStarted).sources)
  && (v as AssistStarted).sources.every((s) => hasStrings(s, 'id', 'kind', 'entryId'));
const ticketPath = (projectId: string, number: number) => ({ path: { projectId, number } });

export const readAssistOptions = (api: ServerApi, projectId: string, number: number) =>
  run(() => api.assist.GET('/projects/{projectId}/tickets/{number}/ai', { params: ticketPath(projectId, number) }), one<AssistOptions>(isAssistOptions));
export const startTicketSummary = (api: ServerApi, projectId: string, number: number, language: AiLanguage) =>
  run(() => api.assist.POST('/projects/{projectId}/tickets/{number}/ai/summary', { params: ticketPath(projectId, number), body: { language } }),
    one<AssistStarted>(isAssistStarted));
export const startReplyDraft = (api: ServerApi, projectId: string, number: number, channel: AssistChannel, goal: string | null) =>
  run(() => api.assist.POST('/projects/{projectId}/tickets/{number}/ai/reply-draft', { params: ticketPath(projectId, number), body: { channel, goal } }),
    one<AssistStarted>(isAssistStarted));

// ---------------------------------------------------------------- AI at requirements and wiki pages (TASK-127)

export type RequirementReviewStarted = AssistTypes['schemas']['RequirementReviewStarted'];
export type RequirementReviewSource = AssistTypes['schemas']['RequirementReviewSource'];
export type RequirementReviewTakeover = AssistTypes['schemas']['RequirementReviewTakeover'];
export type RequirementReviewField = RequirementReviewTakeover['field'];
export type WikiRevisionStarted = AssistTypes['schemas']['WikiRevisionStarted'];
export type WikiRevisionResult = AssistTypes['schemas']['WikiRevisionResult'];
export type WikiRevisionGoal = 'shorter' | 'clearer' | 'factual' | 'custom';
const isReviewStarted = (v: unknown) => hasStrings(v, 'runId', 'language') && typeof (v as RequirementReviewStarted).revision === 'number'
  && (typeof (v as RequirementReviewStarted).version === 'number' || (v as RequirementReviewStarted).version === null)
  && Array.isArray((v as RequirementReviewStarted).sources) && (v as RequirementReviewStarted).sources.every((s) => hasStrings(s, 'id', 'part', 'text'));
const isReviewTakeover = (v: unknown) => record(v) && typeof v.revision === 'number' && typeof v.version === 'number'
  && typeof v.field === 'string' && record(v.content);
const isRevisionStarted = (v: unknown) => hasStrings(v, 'runId', 'language') && typeof (v as WikiRevisionStarted).revision === 'number';
const isRevisionResult = (v: unknown) => record(v) && typeof v.revision === 'number' && record(v.original) && record(v.revised)
  && record(v.document) && Array.isArray(v.notes);

export const readRequirementAssist = (api: ServerApi, requirementId: string, revision: number) =>
  run(() => api.assist.GET('/requirements/{requirementId}/ai', { params: { path: { requirementId }, query: { revision } } }),
    one<{ review: boolean }>((v) => record(v) && typeof v.review === 'boolean'));
/** `version` is the version of the shown requirement for its current revision, null for an older revision (TASK-147, F2). */
export const startRequirementReview = (api: ServerApi, requirementId: string, revision: number, version: number | null, language: AiLanguage) =>
  run(() => api.assist.POST('/requirements/{requirementId}/ai/review', { params: { path: { requirementId } }, body: { revision, version, language } }),
    one<RequirementReviewStarted>(isReviewStarted));
/** The suggestion of a review for the take over into the editor of `field`, checked by the server (TASK-147, F3). */
export const readRequirementTakeover = (api: ServerApi, requirementId: string, runId: string, field: RequirementReviewField) =>
  run(() => api.assist.GET('/requirements/{requirementId}/ai/review/{runId}', { params: { path: { requirementId, runId }, query: { field } } }),
    one<RequirementReviewTakeover>(isReviewTakeover));
export const readWikiAssist = (api: ServerApi, pageId: string, language: WikiLanguage) =>
  run(() => api.assist.GET('/wiki/pages/{pageId}/ai', { params: { path: { pageId }, query: { language } } }),
    one<{ revision: boolean }>((v) => record(v) && typeof v.revision === 'boolean'));
export const startWikiRevision = (api: ServerApi, pageId: string, language: WikiLanguage, revision: number, section: number | null,
  goal: WikiRevisionGoal, text: string | null) =>
  run(() => api.assist.POST('/wiki/pages/{pageId}/ai/revision', { params: { path: { pageId }, query: { language } },
    body: { revision, section, goal, text } }), one<WikiRevisionStarted>(isRevisionStarted));
export const readWikiAiResult = (api: ServerApi, pageId: string, language: WikiLanguage, runId: string) =>
  run(() => api.assist.GET('/wiki/pages/{pageId}/ai/revision/{runId}', { params: { path: { pageId, runId }, query: { language } } }),
    one<WikiRevisionResult>(isRevisionResult));
