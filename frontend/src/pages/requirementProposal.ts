// Where a proposal of the AI review of a requirement may go into the editor (TASK-127, rule 1). Nothing here saves: the result
// only prepares the editor, and the person saves with the normal save. A proposal that cannot be placed without doubt is only
// offered for copying.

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

/** What a source of the review refers to, as the start named it. */
export interface ReviewSource {
  readonly id: string;
  readonly part: string;
  readonly criterion: number | null;
}

/** The field of the editor a proposal goes into; the take over asks the server for exactly this field (TASK-147, F3). */
export type ProposalField = 'title' | 'description' | 'criteria';

export function fieldOf(proposal: Proposal): ProposalField {
  return proposal.kind === 'title' ? 'title' : proposal.kind === 'description' ? 'description' : 'criteria';
}

/** Every start of `part` in `text`, overlapping ones included: "ana" stands twice in "Banana" (TASK-147, F4). */
export function starts(text: string, part: string): number[] {
  const found: number[] = [];
  if (part === '') return found;
  for (let at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + 1)) found.push(at);
  return found;
}

interface TextNode { text: string }

/** One block of the description as the person sees it: its text and the text nodes it is made of, with their place in it. */
interface Block { readonly text: string; readonly nodes: readonly { readonly node: TextNode | null; readonly from: number; readonly to: number }[] }

// The blocks of a stored document that hold text, in order, each as its visible text: text nodes one after the other across
// marks, a hard break as a line break. Nodes of the copy are changed in place.
function blocks(node: unknown, into: Block[]): Block[] {
  if (typeof node !== 'object' || node === null) return into;
  const value = node as { type?: unknown; text?: unknown; content?: unknown };
  if (!Array.isArray(value.content)) return into;
  const inline = value.content.filter((child) => typeof child === 'object' && child !== null
    && ((child as { type?: unknown }).type === 'text' || (child as { type?: unknown }).type === 'hardBreak'));
  if (inline.length > 0) {
    let text = '';
    const nodes: { node: TextNode | null; from: number; to: number }[] = [];
    for (const child of value.content) {
      const item = child as { type?: unknown; text?: unknown };
      const part = item.type === 'text' && typeof item.text === 'string' ? item.text : item.type === 'hardBreak' ? '\n' : '';
      nodes.push({ node: item.type === 'text' && typeof item.text === 'string' ? item as TextNode : null, from: text.length, to: text.length + part.length });
      text += part;
    }
    into.push({ text, nodes });
  }
  value.content.forEach((child) => {
    if (!inline.includes(child)) blocks(child, into);
  });
  return into;
}

/**
 * The place of a proposal in the editor (TASK-127, rule 1; TASK-147, F4): a missing criterion becomes a new criterion. Any other
 * proposal replaces its passage only when the passage stands exactly once in the visible text of the title, all criteria and the
 * description together, overlapping occurrences and occurrences across marks and text nodes counted, when that one occurrence
 * lies in a field a source of the finding names (the title, the description or exactly that criterion), when it lies inside one
 * text node of the description, and when the person may write the field. Null means only copying is offered.
 */
export function proposalFor(finding: Finding, content: ReviewedContent, writable: (field: string) => boolean,
  sources: readonly ReviewSource[]): Proposal | null {
  const suggestion = finding.suggestion?.trim() ?? '';
  if (suggestion === '') return null;
  if (finding.kind === 'missing_criterion') {
    return writable('criteria') && content.criteria !== null && suggestion.length <= CRITERION_MAX ? { kind: 'newCriterion', text: suggestion } : null;
  }
  const passage = finding.location.trim();
  if (passage === '') return null;
  const named = finding.sources.map((id) => sources.find((source) => source.id === id)).filter((s): s is ReviewSource => s !== undefined);
  const title = content.title ?? '';
  const criteria = content.criteria ?? [];
  const description = content.description === null || content.description === undefined ? null : structuredClone(content.description);
  const parts = description === null ? [] : blocks(description, []);
  const inTitle = content.title === null ? [] : starts(title, passage);
  const inCriteria = criteria.map((criterion) => starts(criterion.text, passage));
  const inDescription = parts.map((block) => starts(block.text, passage));
  const total = inTitle.length + inCriteria.reduce((sum, list) => sum + list.length, 0) + inDescription.reduce((sum, list) => sum + list.length, 0);
  if (total !== 1) return null;
  const replaced = (text: string, at: number) => text.slice(0, at) + suggestion + text.slice(at + passage.length);
  if (inTitle.length === 1) {
    if (!named.some((source) => source.part === 'title') || !writable('title')) return null;
    const text = replaced(title, inTitle[0]!);
    return text.trim() !== '' && text.length <= TITLE_MAX ? { kind: 'title', text } : null;
  }
  const criterion = inCriteria.findIndex((list) => list.length === 1);
  if (criterion >= 0) {
    const item = criteria[criterion]!;
    if (!named.some((source) => source.part === 'criterion' && source.criterion === item.id) || !writable('criteria')) return null;
    const text = replaced(item.text, inCriteria[criterion]![0]!);
    return text.trim() !== '' && text.length <= CRITERION_MAX ? { kind: 'criterion', id: item.id, text } : null;
  }
  const index = inDescription.findIndex((list) => list.length === 1);
  const block = parts[index]!;
  const at = inDescription[index]![0]!;
  const holder = block.nodes.find((entry) => entry.node !== null && entry.from <= at && at + passage.length <= entry.to);
  if (!named.some((source) => source.part === 'description') || !writable('description') || suggestion.includes('\n') || holder === undefined) return null;
  holder.node!.text = replaced(holder.node!.text, at - holder.from);
  return { kind: 'description', document: description };
}
