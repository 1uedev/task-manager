// Where a proposal of the AI review of a requirement may go into the editor (TASK-127, rule 1). Nothing here saves: the result
// only prepares the editor, and the person saves with the normal save. A proposal that cannot be placed without doubt is only
// offered for copying.

import { isBlank, javaStrip, strip, visibleTextOf } from './visibleText.ts';

export interface Finding {
  readonly kind: string;
  readonly location: string;
  readonly reason: string;
  readonly suggestion: string | null;
  readonly sources: readonly string[];
}

export interface ReviewedContent {
  readonly title: string | null;
  readonly criteria: readonly { readonly id: number; readonly text: string }[] | null;
  readonly description: unknown;
}

/**
 * What a proposal was computed against (TASK-153, F1): the revision and the version of the requirement the server confirmed for the
 * take over and the raw values of the three fields the editor starts from, as stable text. The editor writes the proposal only
 * where the requirement it opens with still is exactly this, so the guard stands at the write itself and not only in the page that
 * hands the proposal on.
 */
export interface ProposalBase {
  readonly revision: number;
  readonly version: number;
  readonly title: string | null;
  readonly criteria: string | null;
  readonly description: string | null;
}

/** A proposal with the state it was computed against; this is what goes from the review to the editor. */
export interface BoundProposal {
  readonly proposal: Proposal;
  readonly base: ProposalBase;
}

/** The requirement as the editor opens with it: revision, version and the content of the three fields. */
export interface EditorSource {
  readonly revision: number;
  readonly version: number;
  readonly content: ReviewedContent;
}

const rawOf = (value: unknown): string | null => (value === null || value === undefined ? null : JSON.stringify(value));

export function baseOf(source: EditorSource): ProposalBase {
  return {
    revision: source.revision,
    version: source.version,
    title: source.content.title,
    criteria: rawOf(source.content.criteria?.map((criterion) => [criterion.id, criterion.text])),
    description: rawOf(source.content.description),
  };
}

/** The proposal bound to the requirement the server confirmed it for. */
export function bind(proposal: Proposal, source: EditorSource): BoundProposal {
  return { proposal, base: baseOf(source) };
}

/**
 * The proposal the editor may write: only when the requirement it opens with is exactly the state the proposal was computed
 * against, in revision, version, title, criteria and description. Anything else is no proposal, so a reload that slipped in
 * between the check and the opening of the editor never mixes a proposal into other text (TASK-153, F1).
 */
export function adoptable(bound: BoundProposal | null, source: EditorSource): Proposal | null {
  if (bound === null) return null;
  const now = baseOf(source);
  const base = bound.base;
  if (base.revision !== now.revision || base.version !== now.version || base.title !== now.title || base.criteria !== now.criteria
    || base.description !== now.description) return null;
  return bound.proposal;
}

/** The title the editor starts with: the proposed one when the adopted proposal is a title (TASK-153, F1; a write of the proposal). */
export function titleWith(adopted: Proposal | null, title: string): string {
  return adopted?.kind === 'title' ? adopted.text : title;
}

/**
 * The criteria the editor starts with: a new criterion at the end, or the text of one criterion replaced, when the adopted proposal
 * is one (TASK-153, F1; a write of the proposal).
 */
export function criteriaWith<T extends { readonly id: number | null; readonly text: string }>(adopted: Proposal | null, drafts: T[],
  make: (text: string) => T): T[] {
  if (adopted?.kind === 'newCriterion') return [...drafts, make(adopted.text)];
  if (adopted?.kind === 'criterion') return drafts.map((item) => (item.id === adopted.id ? { ...item, text: adopted.text } : item));
  return drafts;
}

export type Proposal =
  | { readonly kind: 'newCriterion'; readonly text: string }
  | { readonly kind: 'title'; readonly text: string }
  | { readonly kind: 'criterion'; readonly id: number; readonly text: string }
  | { readonly kind: 'description'; readonly document: unknown };

const TITLE_MAX = 200;
const CRITERION_MAX = 2000;
const KINDS = new Set(['unclear', 'contradiction', 'missing_criterion', 'not_measurable', 'other']);

// The findings of a suggestion, each checked for its form; anything else is left out.
export function findingsOf(content: Record<string, unknown> | null): Finding[] {
  const list = content?.findings;
  if (!Array.isArray(list)) return [];
  return list.filter((item): item is Finding => typeof item === 'object' && item !== null
    && KINDS.has((item as Finding).kind) && typeof (item as Finding).location === 'string' && typeof (item as Finding).reason === 'string'
    && ((item as Finding).suggestion === null || typeof (item as Finding).suggestion === 'string') && Array.isArray((item as Finding).sources));
}

/** What a source of the review refers to, as the start named it, with exactly the text the model received (TASK-148, F4). */
export interface ReviewSource {
  readonly id: string;
  readonly part: string;
  readonly criterion: number | null;
  readonly text: string;
}

/** The field of the editor a proposal goes into; the take over asks the server for exactly this field (TASK-147, F3). */
export type ProposalField = 'title' | 'description' | 'criteria';

export function fieldOf(proposal: Proposal): ProposalField {
  return proposal.kind === 'title' ? 'title' : proposal.kind === 'description' ? 'description' : 'criteria';
}

/**
 * Every start of `part` in `text`, overlapping ones included: "ana" stands twice in "Banana" (TASK-147, F4). With `limit` the
 * search ends after that many starts, so a passage that stands very often costs no more than one that stands twice (TASK-148).
 */
export function starts(text: string, part: string, limit = Number.POSITIVE_INFINITY): number[] {
  const found: number[] = [];
  if (part === '') return found;
  for (let at = text.indexOf(part); at >= 0 && found.length < limit; at = text.indexOf(part, at + 1)) found.push(at);
  return found;
}

/**
 * The place of a proposal in the editor (TASK-127, rule 1; TASK-147, F4; TASK-148, F4): a missing criterion becomes a new
 * criterion. Any other proposal replaces its passage only when the passage stands exactly once in all sources together, counted
 * in exactly the texts the model received (title, each criterion, the description as one visible text with line breaks between
 * blocks, list items and table cells and at hard breaks, the custom fields with their shown values), overlapping occurrences
 * included; when that source is named by the finding and is the title, the description or a criterion; when the shown field
 * still gives exactly the text of the source; when in the description the occurrence lies inside one text node; and when the
 * person may write the field. Null means only copying is offered.
 */
export function proposalFor(finding: Finding, content: ReviewedContent, writable: (field: string) => boolean,
  sources: readonly ReviewSource[]): Proposal | null {
  const suggestion = strip(finding.suggestion ?? '');
  if (suggestion === '') return null;
  if (finding.kind === 'missing_criterion') {
    return writable('criteria') && content.criteria !== null && suggestion.length <= CRITERION_MAX ? { kind: 'newCriterion', text: suggestion } : null;
  }
  const passage = strip(finding.location);
  if (passage === '') return null;
  // Two starts already decide that the passage is not unique.
  const found = sources.map((source) => starts(source.text, passage, 2));
  if (found.reduce((sum, list) => sum + list.length, 0) !== 1) return null;
  const index = found.findIndex((list) => list.length === 1);
  const source = sources[index]!;
  const at = found[index]![0]!;
  if (!finding.sources.includes(source.id)) return null;
  // The occurrence in the field itself: the shown field must give exactly the text of the source.
  const inField = (value: string) => {
    const stripped = javaStrip(value);
    return stripped.text === source.text ? stripped.start + at : null;
  };
  const replaced = (text: string, from: number) => text.slice(0, from) + suggestion + text.slice(from + passage.length);
  if (source.part === 'title') {
    if (content.title === null || !writable('title')) return null;
    const from = inField(content.title);
    if (from === null) return null;
    const text = replaced(content.title, from);
    return !isBlank(text) && text.length <= TITLE_MAX ? { kind: 'title', text } : null;
  }
  if (source.part === 'criterion') {
    const item = (content.criteria ?? []).find((criterion) => criterion.id === source.criterion);
    if (item === undefined || !writable('criteria')) return null;
    const from = inField(item.text);
    if (from === null) return null;
    const text = replaced(item.text, from);
    return !isBlank(text) && text.length <= CRITERION_MAX ? { kind: 'criterion', id: item.id, text } : null;
  }
  if (source.part !== 'description' || content.description === null || content.description === undefined || !writable('description')
    || suggestion.includes('\n')) return null;
  const description = structuredClone(content.description);
  const shown = visibleTextOf(description);
  if (shown.text !== source.text) return null;
  const holder = shown.pieces.find((piece) => piece.from <= at && at + passage.length <= piece.to);
  if (holder === undefined) return null;
  holder.node.text = replaced(holder.node.text, at - holder.from);
  return { kind: 'description', document: description };
}
