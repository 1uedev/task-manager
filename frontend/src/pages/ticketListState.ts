import type { TicketListQuery } from '../api/product.ts';
import { strip } from './visibleText.ts';

// What the ticket list of a project shows (TASK-181). It is kept in the address behind the project, so a reload, the way back
// from a ticket and a shared link show the same list. The server filters and sorts; unknown values of an address are dropped.
export const SORT_COLUMNS = ['number', 'title', 'status', 'assignee', 'type', 'priority', 'due'] as const;
export type SortColumn = (typeof SORT_COLUMNS)[number];
export const MATCHES = ['all', 'any', 'none', 'untagged'] as const;

export interface ListState {
  readonly q: string;
  // '' for every status, 'state:open', 'state:done' or a status key.
  readonly status: string;
  readonly type: string;
  // '' for everyone, 'me', 'none' or an account.
  readonly assignee: string;
  readonly priority: string;
  readonly tags: readonly string[];
  readonly match: (typeof MATCHES)[number];
  readonly overdue: boolean;
  readonly sort: SortColumn;
  readonly descending: boolean;
}

export const ALL_TICKETS: ListState = {
  q: '', status: '', type: '', assignee: '', priority: '', tags: [], match: 'all', overdue: false, sort: 'number', descending: true,
};
export const MY_OPEN: Partial<ListState> = { assignee: 'me', status: 'state:open' };
export const OVERDUE: Partial<ListState> = { overdue: true };

// The order a column takes on the first click: the newest and the most urgent first, names from A.
export const firstDescending = (column: SortColumn) => column === 'number' || column === 'priority';

const PRIORITIES = ['low', 'normal', 'high', 'critical'];
const ID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;

export function readListState(hash: string): ListState {
  const mark = hash.indexOf('?');
  const query = new URLSearchParams(mark < 0 ? '' : hash.slice(mark + 1));
  const value = (name: string) => query.get(name) ?? '';
  const sort = SORT_COLUMNS.find((column) => column === value('sort')) ?? 'number';
  const order = value('order');
  return {
    q: value('q').slice(0, 200),
    status: value('status'),
    type: value('type'),
    assignee: value('assignee') === 'me' || value('assignee') === 'none' || ID.test(value('assignee')) ? value('assignee') : '',
    priority: PRIORITIES.includes(value('priority')) ? value('priority') : '',
    tags: query.getAll('tag').filter((id) => ID.test(id)).slice(0, 10),
    match: MATCHES.find((match) => match === value('tagMatch')) ?? 'all',
    overdue: value('overdue') === 'true',
    sort,
    descending: order === 'asc' ? false : order === 'desc' ? true : firstDescending(sort),
  };
}

// The part of the address behind the project; empty for the plain list.
export function listSearch(state: ListState): string {
  const query = new URLSearchParams();
  if (state.q !== '') query.set('q', state.q);
  for (const name of ['status', 'type', 'assignee', 'priority'] as const) if (state[name] !== '') query.set(name, state[name]);
  for (const id of state.tags) query.append('tag', id);
  if (state.match !== 'all') query.set('tagMatch', state.match);
  if (state.overdue) query.set('overdue', 'true');
  if (state.sort !== 'number') query.set('sort', state.sort);
  if (state.descending !== firstDescending(state.sort)) query.set('order', state.descending ? 'desc' : 'asc');
  const text = query.toString();
  return text === '' ? '' : `?${text}`;
}

// What the server is asked for, without the paging.
export function listQuery(state: ListState): TicketListQuery {
  const status = state.status === 'state:open' ? { state: 'open' as const } : state.status === 'state:done' ? { state: 'done' as const }
    : state.status !== '' ? { status: [state.status] } : {};
  const tags = state.match === 'untagged' ? { tagMatch: state.match } : state.tags.length > 0 ? { tag: [...state.tags], tagMatch: state.match } : {};
  return {
    ...(strip(state.q) !== '' ? { q: strip(state.q) } : {}),
    ...status,
    ...(state.type !== '' ? { type: [state.type] } : {}),
    ...(state.assignee !== '' ? { assignee: [state.assignee] } : {}),
    ...(state.priority !== '' ? { priority: [state.priority as 'low'] } : {}),
    ...tags,
    ...(state.overdue ? { overdue: true } : {}),
    ...(state.sort !== 'number' || !state.descending ? { sort: state.sort, order: state.descending ? 'desc' as const : 'asc' as const } : {}),
  };
}

// Whether anything narrows the list, for the empty text.
export const narrowed = (state: ListState) => Object.keys(listQuery({ ...state, sort: 'number', descending: true })).length > 0;
