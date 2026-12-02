import type { WikiLanguage, WikiRevisionGoal } from '../api/product.ts';

// The decision right before the AI revision of a wiki draft goes into the editor (TASK-148, F1; TASK-149, F1). It is a pure
// function so every comparison can be proven alone: the page also drops the execution as soon as an input changes, which makes some
// of the comparisons unreachable through the interface, and a second layer that no test can reach alone is no layer.

/** The inputs an execution is bound to from the click on. */
export interface Binding {
  readonly pageId: string;
  readonly language: WikiLanguage;
  readonly section: string;
  readonly goal: WikiRevisionGoal;
  readonly own: string | null;
  readonly revision: number;
}

/** What the editor shows when nothing of it is unsaved: the saved revision it builds on and its document as JSON. */
export interface EditorShown {
  readonly revision: number;
  readonly document: string;
}

export function sameBinding(a: Binding | null, b: Binding): boolean {
  return a !== null && a.pageId === b.pageId && a.language === b.language && a.section === b.section
    && a.goal === b.goal && a.own === b.own && a.revision === b.revision;
}

export type TakeOverVerdict = 'insert' | 'changedMeanwhile' | 'choiceChanged';

/**
 * Whether the checked document may go into the editor now. {@code clicked} is what the editor showed at the click, {@code now} what
 * it shows at this moment (null while a save runs, a conflict is open or own input is unsaved), {@code binding} the inputs of the
 * click, {@code live} the inputs now and {@code bound} the binding the page still holds.
 */
export function takeOverVerdict(clicked: EditorShown, now: EditorShown | null, binding: Binding, live: Binding, bound: Binding | null): TakeOverVerdict {
  if (now === null || now.revision !== clicked.revision || now.document !== clicked.document) return 'changedMeanwhile';
  if (!sameBinding(binding, live) || bound !== binding) return 'choiceChanged';
  return 'insert';
}
